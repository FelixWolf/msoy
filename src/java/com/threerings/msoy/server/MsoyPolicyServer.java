//
// $Id$

package com.threerings.msoy.server;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import com.google.common.primitives.Ints;

import static com.threerings.msoy.Log.log;

/**
 * Serves Flash socket policy files. Runs stand-alone on the production machines (as it needs a
 * privileged port) and inside the server when developing.
 */
public class MsoyPolicyServer
{
    /**
     * Entry point for the stand-alone server.
     */
    public static void main (String[] args) throws IOException
    {
        init(); // our accept thread will keep the JVM running
    }

    public static MsoyPolicyServer init ()
        throws IOException
    {
        return init(null);
    }

    /**
     * Initialize with all the msoy bits.
     */
    public static MsoyPolicyServer init (int[] otherNodePorts)
        throws IOException
    {
        int[] ports = Ints.concat(ServerConfig.serverPorts,
            (otherNodePorts == null) ? new int[0] : otherNodePorts,
            new int[] { ServerConfig.gameServerPort });
        return new MsoyPolicyServer(ServerConfig.socketPolicyPort, ports);
    }

    /**
     * Creates and starts a policy server.
     *
     * @param port the port to listen on.
     * @param allowed the ports to which Flash is allowed to connect.
     */
    public MsoyPolicyServer (int port, int... allowed)
        throws IOException
    {
        _policy = createPolicy(port, allowed).getBytes(StandardCharsets.UTF_8);
        _socket = new ServerSocket();
        _socket.setReuseAddress(true);
        _socket.bind(new InetSocketAddress(port));
        log.info("Policy server listening on port " + getPort() + ".");

        new Thread("PolicyServer") {
            @Override public void run () {
                acceptConnections();
            }
        }.start();
    }

    /**
     * Returns the port on which we're listening.
     */
    public int getPort ()
    {
        return _socket.getLocalPort();
    }

    /**
     * Stops listening for connections.
     */
    public void shutdown ()
    {
        try {
            _socket.close();
        } catch (IOException ioe) {
            log.warning("Failed to close policy server socket", ioe);
        }
        _executor.shutdownNow();
    }

    protected static String createPolicy (int port, int... allowed)
    {
        StringBuilder policy = new StringBuilder("<?xml version=\"1.0\"?>\n")
            .append("<cross-domain-policy>\n");
        // if we're running on 843, serve a master policy file
        if (port == MASTER_PORT) {
            policy.append("  <site-control permitted-cross-domain-policies=\"master-only\"/>\n");
        }
        return policy.append("  <allow-access-from domain=\"*\" to-ports=\"")
            .append(Ints.join(",", allowed)).append("\"/>\n")
            .append("</cross-domain-policy>\n\n").toString();
    }

    protected void acceptConnections ()
    {
        while (!_socket.isClosed()) {
            final Socket client;
            try {
                client = _socket.accept();
            } catch (IOException ioe) {
                if (!_socket.isClosed()) {
                    log.warning("Policy server failed to accept connection", ioe);
                    try {
                        Thread.sleep(100); // we may be out of file descriptors, don't spin
                    } catch (InterruptedException ie) {
                        return;
                    }
                }
                continue;
            }
            try {
                _executor.execute(new Runnable() {
                    public void run () {
                        serve(client);
                    }
                });
            } catch (RejectedExecutionException ree) {
                close(client); // we're swamped or shutting down
            }
        }
    }

    protected void serve (Socket client)
    {
        try {
            client.setSoTimeout(READ_TIMEOUT);
            // we have but one thing to say so there's no need to wait to be asked
            client.getOutputStream().write(_policy);
            client.shutdownOutput();
            // read (some of) the request, as closing a socket that has unread data resets the
            // connection which can cause the client to lose our response
            InputStream in = client.getInputStream();
            for (int ii = 0; ii < MAX_REQUEST && in.read() > 0; ii++) {}
        } catch (IOException ioe) {
            // they went away or were too slow; nothing to be done
        } finally {
            close(client);
        }
    }

    protected static void close (Socket socket)
    {
        try {
            socket.close();
        } catch (IOException ioe) {
            // we don't care
        }
    }

    protected final byte[] _policy;
    protected final ServerSocket _socket;

    /** Bounded, so that a flood of connections can't exhaust our threads or memory. */
    protected final ThreadPoolExecutor _executor = new ThreadPoolExecutor(
        MAX_THREADS, MAX_THREADS, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<Runnable>(256));
    {
        _executor.allowCoreThreadTimeOut(true);
    }

    protected static final int MASTER_PORT = 843;
    protected static final int MAX_THREADS = 16;
    protected static final int MAX_REQUEST = 64; // bytes
    protected static final int READ_TIMEOUT = 2000; // milliseconds
}
