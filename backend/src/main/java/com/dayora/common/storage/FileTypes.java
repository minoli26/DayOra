package com.dayora.common.storage;

import org.apache.tika.Tika;
import org.apache.tika.mime.MimeType;
import org.apache.tika.mime.MimeTypeException;
import org.apache.tika.mime.MimeTypes;

/** Recognises files by their content (Apache Tika), not by the name or type the browser sent. */
public final class FileTypes {

    private static final Tika TIKA = new Tika();

    private FileTypes() {
    }

    /**
     * @param start the first bytes of the file
     * @param contentType the claimed type. Office files are ZIP or OLE containers that only differ by their file name
     *                    ending, so the ending of the claimed type is given as a hint; it can not turn one format into another.
     */
    public static boolean matches(byte[] start, String contentType) {
        try {
            MimeType claimed = MimeTypes.getDefaultMimeTypes().forName(contentType);
            return claimed.getName().equals(TIKA.detect(start, "file" + claimed.getExtension()));
        } catch (MimeTypeException e) {
            return false;
        }
    }
}
