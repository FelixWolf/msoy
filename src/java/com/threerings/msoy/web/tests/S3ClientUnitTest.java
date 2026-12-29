//
// $Id$

package com.threerings.msoy.web.tests;

import java.util.Map;
import java.util.TreeMap;

import org.junit.Test;

import com.threerings.msoy.web.server.S3Client;

import static org.junit.Assert.*;

/**
 * Checks our request signatures against the examples (and fake credentials) in Amazon's docs:
 * https://docs.aws.amazon.com/AmazonS3/latest/API/sig-v4-header-based-auth.html
 */
public class S3ClientUnitTest
{
    @Test public void testSignGet ()
    {
        Map<String, String> headers = headers(EMPTY_HASH);
        headers.put("range", "bytes=0-9");
        assertEquals(PREFIX + "host;range;x-amz-content-sha256;x-amz-date,Signature=" +
            "f0e8bdb87c964420e857bd35b5d6ed310bd44f0170aba48dd91039c6036bdb41",
            _client.testSign("GET", "test.txt", headers, EMPTY_HASH));
    }

    @Test public void testSignPut ()
    {
        String hash = "44ce7dd67c959e0d3524ffac1771dfbba87d2b6b4b4e99e42034a8b803f8b072";
        Map<String, String> headers = headers(hash);
        headers.put("date", "Fri, 24 May 2013 00:00:00 GMT");
        headers.put("x-amz-storage-class", "REDUCED_REDUNDANCY");
        assertEquals(PREFIX +
            "date;host;x-amz-content-sha256;x-amz-date;x-amz-storage-class,Signature=" +
            "98ad721746da40c64f1a55b78f14c238d841ea1380cd77a1b5971af0ece108bd",
            _client.testSign("PUT", "test$file.text", headers, hash));
    }

    protected static Map<String, String> headers (String hash)
    {
        Map<String, String> headers = new TreeMap<String, String>();
        headers.put("host", "examplebucket.s3.amazonaws.com");
        headers.put("x-amz-content-sha256", hash);
        headers.put("x-amz-date", "20130524T000000Z");
        return headers;
    }

    protected static class TestClient extends S3Client
    {
        public TestClient () {
            super("https", "s3.amazonaws.com", 443, "us-east-1", "AKIAIOSFODNN7EXAMPLE",
                  "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY");
        }

        public String testSign (
            String method, String name, Map<String, String> headers, String hash) {
            return sign(method, "/" + encode(name), headers, hash);
        }
    }

    protected final TestClient _client = new TestClient();

    protected static final String PREFIX = "AWS4-HMAC-SHA256 Credential=" +
        "AKIAIOSFODNN7EXAMPLE/20130524/us-east-1/s3/aws4_request,SignedHeaders=";
    protected static final String EMPTY_HASH =
        "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
}
