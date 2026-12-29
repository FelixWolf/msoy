//
// $Id$

package com.threerings.msoy.web.server;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.Map;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.google.common.base.Joiner;

import com.samskivert.util.StringUtil;

import com.threerings.msoy.server.ServerConfig;

/**
 * Stores and deletes objects in S3, or something that is compatible with it. Requests are signed
 * using version 4 of Amazon's signature process, as Amazon no longer accepts older ones.
 */
public class S3Client
{
    /**
     * Creates a client that uses the settings in our server configuration.
     */
    public static S3Client create ()
    {
        String host = ServerConfig.mediaS3Host;
        String region = ServerConfig.config.getValue("media_s3region", "");
        if (region.isEmpty()) {
            // non-Amazon servers generally pretend to be in us-east-1
            Matcher m = REGION_PATTERN.matcher(host);
            region = m.matches() ? m.group(1) : "us-east-1";
        }
        return new S3Client(ServerConfig.mediaS3Secure ? "https" : "http", host,
            ServerConfig.mediaS3Port, region, ServerConfig.mediaS3Id, ServerConfig.mediaS3Key);
    }

    public S3Client (
        String protocol, String host, int port, String region, String id, String key)
    {
        _protocol = protocol;
        _host = host;
        _port = port;
        _region = region;
        _id = id;
        _key = key;
    }

    /**
     * Uploads a file and makes it readable by everyone.
     */
    public void putObject (String bucket, String name, File file, String mimeType,
                           Map<String, String> headers)
        throws IOException
    {
        Map<String, String> allHeaders = new TreeMap<String, String>(headers);
        allHeaders.put("Content-Type", mimeType);
        allHeaders.put("x-amz-acl", "public-read");
        execute("PUT", bucket, name, file, allHeaders);
    }

    /**
     * Deletes an object. This succeeds if there is no such object.
     */
    public void deleteObject (String bucket, String name)
        throws IOException
    {
        execute("DELETE", bucket, name, null, Collections.<String, String>emptyMap());
    }

    protected void execute (
        String method, String bucket, String name, File body, Map<String, String> headers)
        throws IOException
    {
        String path = "/" + encode(bucket) + "/" + encode(name);
        // URL only includes the port in the Host header if it's not the default one
        URL url = new URL(_protocol, _host, (_port == ("https".equals(_protocol) ? 443 : 80)) ?
                          -1 : _port, path);
        String hash = hash(body);

        Map<String, String> signed = new TreeMap<String, String>();
        signed.put("host", url.getAuthority());
        signed.put("x-amz-content-sha256", hash);
        signed.put("x-amz-date", format("yyyyMMdd'T'HHmmss'Z'", new Date()));
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            signed.put(entry.getKey().toLowerCase(), entry.getValue());
        }
        String auth = sign(method, path, signed, hash);

        HttpURLConnection conn = (HttpURLConnection)url.openConnection();
        conn.setConnectTimeout(TIMEOUT);
        conn.setReadTimeout(TIMEOUT);
        conn.setInstanceFollowRedirects(false);
        conn.setRequestMethod(method);
        for (Map.Entry<String, String> entry : signed.entrySet()) {
            if (!entry.getKey().equals("host")) { // this one is supplied by the connection
                conn.setRequestProperty(entry.getKey(), entry.getValue());
            }
        }
        conn.setRequestProperty("Authorization", auth);
        try {
            if (body != null) {
                conn.setDoOutput(true);
                conn.setFixedLengthStreamingMode(body.length());
                try (OutputStream out = conn.getOutputStream()) {
                    Files.copy(body.toPath(), out);
                }
            }
            int code = conn.getResponseCode();
            if (code / 100 != 2) {
                throw new IOException("S3 request failed [method=" + method + ", url=" + url +
                    ", code=" + code + ", response=" + readError(conn) + "].");
            }
        } finally {
            conn.disconnect();
        }
    }

    /**
     * Returns the Authorization header for a request without query parameters.
     *
     * @param headers all of the headers to be signed, with lower case names in sorted order.
     */
    protected String sign (String method, String path, Map<String, String> headers, String hash)
    {
        String names = Joiner.on(";").join(headers.keySet());
        StringBuilder request = new StringBuilder(method).append("\n").append(path).append("\n\n");
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            request.append(entry.getKey()).append(":").append(entry.getValue().trim())
                .append("\n");
        }
        request.append("\n").append(names).append("\n").append(hash);

        String time = headers.get("x-amz-date"), date = time.substring(0, 8);
        String scope = date + "/" + _region + "/s3/aws4_request";
        String toSign = "AWS4-HMAC-SHA256\n" + time + "\n" + scope + "\n" +
            StringUtil.hexlate(sha256().digest(bytes(request.toString())));

        byte[] key = bytes("AWS4" + _key);
        for (String part : new String[] { date, _region, "s3", "aws4_request" }) {
            key = hmac(key, part);
        }
        return "AWS4-HMAC-SHA256 Credential=" + _id + "/" + scope + ",SignedHeaders=" + names +
            ",Signature=" + StringUtil.hexlate(hmac(key, toSign));
    }

    protected static String encode (String text)
    {
        StringBuilder buf = new StringBuilder();
        for (byte b : bytes(text)) {
            char c = (char)(b & 0xFF);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') ||
                "-_.~/".indexOf(c) >= 0) {
                buf.append(c);
            } else {
                buf.append(String.format("%%%02X", b & 0xFF));
            }
        }
        return buf.toString();
    }

    protected static String hash (File file)
        throws IOException
    {
        MessageDigest digest = sha256();
        if (file != null) {
            try (InputStream in = Files.newInputStream(file.toPath())) {
                byte[] buffer = new byte[8192];
                for (int read; (read = in.read(buffer)) > 0; ) {
                    digest.update(buffer, 0, read);
                }
            }
        }
        return StringUtil.hexlate(digest.digest());
    }

    protected static String readError (HttpURLConnection conn)
        throws IOException
    {
        try (InputStream in = conn.getErrorStream()) {
            byte[] buffer = new byte[1024];
            int read = (in == null) ? 0 : in.read(buffer);
            return new String(buffer, 0, Math.max(0, read), StandardCharsets.UTF_8);
        }
    }

    protected static String format (String pattern, Date date)
    {
        SimpleDateFormat format = new SimpleDateFormat(pattern);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(date);
    }

    protected static MessageDigest sha256 ()
    {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (GeneralSecurityException gse) {
            throw new RuntimeException(gse); // every JVM is required to support it
        }
    }

    protected static byte[] hmac (byte[] key, String data)
    {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(bytes(data));
        } catch (GeneralSecurityException gse) {
            throw new RuntimeException(gse); // every JVM is required to support it
        }
    }

    protected static byte[] bytes (String text)
    {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    protected final String _protocol, _host, _region, _id, _key;
    protected final int _port;

    /** Matches the likes of s3.eu-west-1.amazonaws.com and s3-us-west-2.amazonaws.com. */
    protected static final Pattern REGION_PATTERN =
        Pattern.compile("s3[.-]([a-z0-9-]+)\\.amazonaws\\.com");

    protected static final int TIMEOUT = 60 * 1000; // milliseconds
}
