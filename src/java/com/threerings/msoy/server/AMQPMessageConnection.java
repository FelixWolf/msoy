//
// $Id$

package com.threerings.msoy.server;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.google.common.collect.Maps;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Address;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.DefaultConsumer;
import com.rabbitmq.client.Envelope;

import com.threerings.messaging.AddressedMessageListener;
import com.threerings.messaging.DestinationAddress;
import com.threerings.messaging.InMessage;
import com.threerings.messaging.MessageConnection;
import com.threerings.messaging.MessageSender;
import com.threerings.messaging.OutMessage;
import com.threerings.messaging.ReplyingDestination;

import static com.threerings.msoy.Log.log;

/**
 * Connects us to a RabbitMQ server. This replaces the implementation in the threerings library,
 * which requires version 1.x of the RabbitMQ client.
 */
public class AMQPMessageConnection
    implements MessageConnection
{
    /**
     * Creates a connection and starts trying to establish it in the background. Once established
     * it is maintained, along with our listeners, by the RabbitMQ client.
     */
    public AMQPMessageConnection (ConnectionFactory factory, Address[] addresses)
    {
        _factory = factory;
        _factory.setAutomaticRecoveryEnabled(true);
        _factory.setTopologyRecoveryEnabled(true);
        _factory.setNetworkRecoveryInterval(RETRY_SECONDS * 1000);
        _addresses = addresses;
        _executor.execute(_connector);
    }

    // from interface MessageConnection
    public synchronized void listen (AddressedMessageListener listener)
    {
        if (_listeners.containsKey(listener)) {
            return;
        }
        _listeners.put(listener, null);
        if (_conn != null) {
            subscribe(listener);
        }
    }

    // from interface MessageConnection
    public synchronized void removeListener (AddressedMessageListener listener)
    {
        close(_listeners.remove(listener));
    }

    // from interface MessageConnection
    public MessageSender getSender ()
    {
        return _sender;
    }

    // from interface MessageConnection
    public void close ()
        throws IOException
    {
        _executor.shutdownNow();
        synchronized (this) {
            _closed = true;
            if (_conn != null) {
                _conn.close(CLOSE_TIMEOUT);
                _conn = null;
            }
        }
    }

    protected void connect ()
    {
        Connection conn;
        try {
            conn = _factory.newConnection(_addresses);
        } catch (IOException e) {
            retry(e);
            return;
        } catch (TimeoutException e) {
            retry(e);
            return;
        }

        synchronized (this) {
            if (_closed) {
                conn.abort();
                return;
            }
            log.info("Connected to RabbitMQ server.");
            _conn = conn;
            for (AddressedMessageListener listener : _listeners.keySet()) {
                subscribe(listener);
            }
        }
    }

    protected void retry (Exception cause)
    {
        if (!_executor.isShutdown()) {
            if (!_warned) {
                log.warning("Cannot connect to RabbitMQ server. Will keep trying.", cause);
                _warned = true;
            }
            _executor.schedule(_connector, RETRY_SECONDS, TimeUnit.SECONDS);
        }
    }

    /** Must be called while synchronized and connected. */
    protected void subscribe (final AddressedMessageListener listener)
    {
        final DestinationAddress addr = listener.address;
        Channel channel = null;
        try {
            channel = _conn.createChannel();
            channel.exchangeDeclare(addr.exchange, "direct", true);
            channel.queueDeclare(listener.queueName, true, false, false, null);
            channel.queueBind(listener.queueName, addr.exchange, addr.getRoutingKey());
            // deliver one message at a time, listeners expect to be called in order
            channel.basicQos(1);
            channel.basicConsume(listener.queueName, false, new DefaultConsumer(channel) {
                @Override public void handleDelivery (String tag, Envelope envelope,
                        AMQP.BasicProperties props, byte[] body) {
                    log.info("Message received from RabbitMQ", "queue", listener.queueName);
                    try {
                        listener.received(new Message(getChannel(), addr, envelope, props, body));
                    } catch (Exception e) {
                        log.warning("Failed to process RabbitMQ message",
                            "queue", listener.queueName, e);
                    }
                }
            });
            _listeners.put(listener, channel);

        } catch (IOException ioe) {
            log.warning("Could not listen on queue", "queue", listener.queueName,
                "address", addr, ioe);
            close(channel);
        }
    }

    protected static void close (Channel channel)
    {
        if (channel != null) {
            try {
                channel.abort();
            } catch (IOException ioe) {
                log.warning("Failed to close RabbitMQ channel", ioe);
            }
        }
    }

    protected static class Message implements InMessage
    {
        public Message (Channel channel, DestinationAddress addr, Envelope envelope,
                        AMQP.BasicProperties props, byte[] body) {
            _channel = channel;
            _addr = addr;
            _envelope = envelope;
            _props = props;
            _body = body;
        }

        public byte[] getBody () {
            return _body;
        }

        public void ack () throws IOException {
            _channel.basicAck(_envelope.getDeliveryTag(), false);
        }

        public void reply (OutMessage message) throws IOException {
            _channel.basicPublish(_addr.exchange, _props.getReplyTo(), _props,
                                  message.encodeMessage());
        }

        protected final Channel _channel;
        protected final DestinationAddress _addr;
        protected final Envelope _envelope;
        protected final AMQP.BasicProperties _props;
        protected final byte[] _body;
    }

    protected final MessageSender _sender = new MessageSender() {
        public void sendMessage (OutMessage message, DestinationAddress addr) throws IOException {
            Connection conn;
            synchronized (AMQPMessageConnection.this) {
                conn = _conn;
            }
            if (conn == null) {
                throw new IOException("Not connected to RabbitMQ server.");
            }
            Channel channel = conn.createChannel();
            try {
                channel.exchangeDeclare(addr.exchange, "direct", true);
                channel.basicPublish(addr.exchange, addr.getRoutingKey(), null,
                                     message.encodeMessage());
            } finally {
                try {
                    channel.close();
                } catch (TimeoutException te) {
                    throw new IOException(te);
                }
            }
        }

        public ReplyingDestination createReplyingDestination (DestinationAddress addr) {
            throw new UnsupportedOperationException(); // nothing in Whirled uses this
        }

        public void close () {
            // nothing to do, channels are closed as soon as we're done with them
        }
    };

    protected final Runnable _connector = new Runnable() {
        public void run () {
            connect();
        }
    };

    protected final ConnectionFactory _factory;
    protected final Address[] _addresses;
    protected final ScheduledExecutorService _executor =
        Executors.newSingleThreadScheduledExecutor();

    /** Maps our listeners to the channel on which they're listening, if we're connected. */
    protected final Map<AddressedMessageListener, Channel> _listeners = Maps.newLinkedHashMap();

    protected Connection _conn;
    protected boolean _closed, _warned;

    protected static final int RETRY_SECONDS = 5;
    protected static final int CLOSE_TIMEOUT = 2000; // milliseconds
}
