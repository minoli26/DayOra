package com.dayora.finance.smartentry.ocr;

import java.io.IOException;

/** E08-05: turns a receipt photo into plain text. */
public interface OcrEngine {

    boolean available();

    String read(byte[] image) throws IOException;
}
