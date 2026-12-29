//
// $Id$

package com.threerings.msoy.web.server;

import java.io.IOException;
import java.io.PrintWriter;

import javax.servlet.ServletException;
import javax.servlet.ServletOutputStream;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.UnavailableException;
import javax.servlet.WriteListener;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpServletResponseWrapper;

import org.eclipse.jetty.ee8.nested.Request;
import org.eclipse.jetty.ee8.servlet.ServletHolder;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.util.thread.QueuedThreadPool;

import com.threerings.util.RunningStats;

import com.threerings.pulse.jetty.server.persist.JettyPulseRecord;
import com.threerings.pulse.server.AbstractPulseManager;
import com.threerings.pulse.server.persist.PulseRecord;

import static com.threerings.msoy.Log.log;

/**
 * A Jetty server that reports statistics to Pulse. This is a port of Pulse's
 * JettyPulseHttpServer, which only works with the long since abandoned Jetty 6.
 */
public class PulseHttpServer extends Server
    implements AbstractPulseManager.Recorder
{
    /**
     * @param longResponse the number of milliseconds a servlet can spend generating a response
     * before we log a warning.
     */
    public PulseHttpServer (int longResponse)
    {
        super(new QueuedThreadPool());
        _longResponse = longResponse;
    }

    // from interface AbstractPulseManager.Recorder
    public Class<? extends PulseRecord> getRecordClass ()
    {
        return JettyPulseRecord.class;
    }

    // from interface AbstractPulseManager.Recorder
    public PulseRecord takePulse (long now)
    {
        JettyPulseRecord record = new JettyPulseRecord();
        RunningStats total, processing, queued;
        synchronized (_statLock) {
            total = _responseTotal;
            processing = _responseProcessing;
            queued = _queuedRequests;
            _responseTotal = new RunningStats();
            _responseProcessing = new RunningStats();
            _queuedRequests = new RunningStats();
            record.exceptions = _exceptions;
            _exceptions = 0;
        }
        record.threads = getThreadPool().getThreads();
        if (queued.getNumSamples() > 0) {
            record.queuedMax = queued.getMax();
        }
        record.queuedMean = queued.getMean();
        record.responseTotalMean = total.getMean();
        record.responseTotalStdDev = total.getStandardDeviation();
        record.responses = total.getNumSamples();
        record.responseProcessingMean = processing.getMean();
        record.responseProcessingStdDev = processing.getStandardDeviation();
        return record;
    }

    /** Times the servlet that it holds. */
    protected class PulseServletHolder extends ServletHolder
    {
        public PulseServletHolder (HttpServlet servlet)
        {
            super(servlet);
        }

        @Override
        public void handle (Request baseRequest, ServletRequest req, ServletResponse rsp)
            throws ServletException, UnavailableException, IOException
        {
            long start = System.currentTimeMillis();
            TimingResponse trsp = new TimingResponse((HttpServletResponse)rsp);
            boolean failed = true;
            try {
                super.handle(baseRequest, req, trsp);
                failed = false;
            } finally {
                if (failed) {
                    synchronized (_statLock) {
                        _exceptions++;
                    }
                }
            }

            // don't blame the servlet for the time spent writing to a slow client
            long total = System.currentTimeMillis() - start;
            long processing = total - trsp.ioMillis;
            if (processing > _longResponse) {
                log.warning("Long response generation", "servlet", getName(),
                    "path", ((HttpServletRequest)req).getRequestURI(), "millis", processing);
            }
            int queued = ((QueuedThreadPool)getThreadPool()).getQueueSize();
            synchronized (_statLock) {
                _queuedRequests.addSample(queued);
                _responseTotal.addSample(total);
                _responseProcessing.addSample(processing);
            }
        }
    }

    /** Keeps track of how long is spent writing the response. */
    protected static class TimingResponse extends HttpServletResponseWrapper
    {
        public long ioMillis;

        public TimingResponse (HttpServletResponse rsp)
        {
            super(rsp);
        }

        @Override
        public ServletOutputStream getOutputStream () throws IOException
        {
            if (_out == null) {
                _out = new TimingOutputStream(super.getOutputStream());
            }
            return _out;
        }

        @Override
        public PrintWriter getWriter () throws IOException
        {
            // writers are used for small responses, so we don't bother to time them
            return super.getWriter();
        }

        protected class TimingOutputStream extends ServletOutputStream
        {
            public TimingOutputStream (ServletOutputStream out) {
                _target = out;
            }

            @Override public void write (int b) throws IOException {
                _target.write(b); // buffered, and too fine grained to be worth timing
            }

            @Override public void write (byte[] data, int off, int len) throws IOException {
                long start = System.currentTimeMillis();
                try {
                    _target.write(data, off, len);
                } finally {
                    ioMillis += System.currentTimeMillis() - start;
                }
            }

            @Override public void flush () throws IOException {
                long start = System.currentTimeMillis();
                try {
                    _target.flush();
                } finally {
                    ioMillis += System.currentTimeMillis() - start;
                }
            }

            @Override public void close () throws IOException {
                long start = System.currentTimeMillis();
                try {
                    _target.close();
                } finally {
                    ioMillis += System.currentTimeMillis() - start;
                }
            }

            @Override public boolean isReady () {
                return _target.isReady();
            }

            @Override public void setWriteListener (WriteListener listener) {
                _target.setWriteListener(listener);
            }

            protected final ServletOutputStream _target;
        }

        protected ServletOutputStream _out;
    }

    protected final int _longResponse;

    protected final Object _statLock = new Object();
    protected int _exceptions;
    protected RunningStats _responseTotal = new RunningStats();
    protected RunningStats _responseProcessing = new RunningStats();
    protected RunningStats _queuedRequests = new RunningStats();
}
