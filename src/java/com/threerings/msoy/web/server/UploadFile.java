//
// $Id$

package com.threerings.msoy.web.server;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import org.apache.commons.io.IOUtils;
import org.apache.commons.io.output.NullOutputStream;

import com.samskivert.io.StreamUtil;
import com.samskivert.util.StringUtil;

import com.threerings.msoy.data.all.MediaMimeTypes;

import static com.threerings.msoy.Log.log;

/**
 * Wrap various file objects and provide useful methods for dealing with uploaded file data.
 */
public abstract class UploadFile
{
    /**
     * Returns the mime type detected from the wrapped file data.
     */
    public abstract byte getMimeType ();

    /**
     * Returns the mime type as a string.
     */
    public String getMimeTypeAsString ()
    {
        return MediaMimeTypes.mimeTypeToString(getMimeType());
    }

    /**
     * Returns the hash generated from the file data.
     */
    // TODO: should not throw IOException
    public String getHash ()
        throws IOException
    {
        if (_hash == null) {
            _hash = generateHash();
        }
        return _hash;
    }

    /**
     * Returns an input stream from the file data wrapped by this UploadFile.
     */
    public abstract InputStream getInputStream () throws IOException;

    /**
     * Returns the name of the original file wrapped by this UploadFile.
     */
    public abstract String getOriginalName ();

    /**
     * Read data from a FileItem, calculating and returning a SHA hash.
     * @return the hash as hex in a string.
     * @throws RuntimeException if no SHA hash implementation could be found.
     */
    protected String generateHash ()
        throws IOException
    {
        MessageDigest digest = null;
        try {
            digest = MessageDigest.getInstance("SHA");
        } catch (NoSuchAlgorithmException nsa) {
            throw new RuntimeException(nsa.getMessage());
        }

        // read from the input stream and append to the digest, sending the bits to /dev/null
        InputStream digestIn = new DigestInputStream(getInputStream(), digest);
        OutputStream devOut = NullOutputStream.INSTANCE;
        try {
            IOUtils.copy(digestIn, devOut);

        } finally {
            StreamUtil.close(digestIn);
            StreamUtil.close(devOut);
        }

        // return the hash
        return StringUtil.hexlate(digest.digest());
    }

    /**
     * Determine the mime type of the FileItem.
     */
    protected byte detectMimeType ()
        throws IOException
    {
        byte mimeType;

        // try inferring the type from the file name
        mimeType = MediaMimeTypes.suffixToMimeType(getOriginalName());
        if (mimeType != MediaMimeTypes.INVALID_MIME_TYPE) {
            return mimeType;
        }

        // if we could not discern from the file path, try determining the mime type
        // from the file data itself.
        byte[] header = new byte[MAGIC_LENGTH];
        InputStream in = getInputStream();
        try {
            IOUtils.read(in, header); // leaves zeros at the end if there's not enough data
        } finally {
            StreamUtil.close(in);
        }
        mimeType = sniffMimeType(header);
        if (mimeType != MediaMimeTypes.INVALID_MIME_TYPE) {
            log.info("Magically determined unknown mime type [type=" +
                     MediaMimeTypes.mimeTypeToString(mimeType) +
                     ", name=" + getOriginalName() + "].");
        }
        return mimeType;
    }

    /**
     * Identifies the types of media that we support by the first {@link #MAGIC_LENGTH} bytes.
     */
    public static byte sniffMimeType (byte[] header)
    {
        String magic = new String(header, StandardCharsets.ISO_8859_1);
        if (magic.startsWith("\u0089PNG\r\n\u001a\n")) {
            return MediaMimeTypes.IMAGE_PNG;
        } else if (magic.startsWith("\u00ff\u00d8\u00ff")) {
            return MediaMimeTypes.IMAGE_JPEG;
        } else if (magic.startsWith("GIF87a") || magic.startsWith("GIF89a")) {
            return MediaMimeTypes.IMAGE_GIF;
        } else if (magic.startsWith("ID3") || magic.startsWith("\u00ff\u00fb")) {
            return MediaMimeTypes.AUDIO_MPEG;
        } else if (magic.startsWith("FLV\u0001")) {
            return MediaMimeTypes.VIDEO_FLASH;
        } else if (magic.startsWith("FWS") || magic.startsWith("CWS")) {
            return MediaMimeTypes.APPLICATION_SHOCKWAVE_FLASH;
        } else if (magic.startsWith("PK\u0003\u0004")) {
            return MediaMimeTypes.APPLICATION_ZIP;
        } else {
            return MediaMimeTypes.INVALID_MIME_TYPE;
        }
    }

    protected byte _detectedMimeType;
    protected String _hash;

    /** The number of bytes needed to identify the media we support. */
    protected static final int MAGIC_LENGTH = 8;

    /** Used when generating the hash */
    protected static final int HASH_BUFFER_SIZE = 4096;
}
