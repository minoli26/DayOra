package com.dayora.finance.smartentry.ocr;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Runs the Tesseract command-line tool (installed in the backend Docker image). The photo goes in on stdin and
 * the text comes back on stdout, so nothing is written to disk.
 */
@Component
public class TesseractCliOcrEngine implements OcrEngine {

    private static final Logger log = LoggerFactory.getLogger(TesseractCliOcrEngine.class);

    private final String command;
    private final String language;
    private final int timeoutSeconds;
    private volatile Boolean available;

    public TesseractCliOcrEngine(@Value("${dayora.ocr.command:tesseract}") String command,
                                 @Value("${dayora.ocr.language:eng}") String language,
                                 @Value("${dayora.ocr.timeout-seconds:20}") int timeoutSeconds) {
        this.command = command;
        this.language = language;
        this.timeoutSeconds = timeoutSeconds;
    }

    @Override
    public boolean available() {
        Boolean a = available;
        if (a == null) {
            a = check();
            available = a;
        }
        return a;
    }

    private boolean check() {
        try {
            Process p = new ProcessBuilder(command, "--version").redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            return p.waitFor(5, TimeUnit.SECONDS) && p.exitValue() == 0;
        } catch (IOException e) {
            log.info("Tesseract not found ({}); receipt scanning is off", e.getMessage());
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public String read(byte[] image) throws IOException {
        Process p = new ProcessBuilder(List.of(command, "stdin", "stdout", "-l", language, "--psm", "6")).start();
        CompletableFuture<byte[]> out = CompletableFuture.supplyAsync(() -> drain(p.getInputStream()));
        CompletableFuture<byte[]> err = CompletableFuture.supplyAsync(() -> drain(p.getErrorStream()));
        try (OutputStream in = p.getOutputStream()) {
            in.write(image);
        }
        try {
            if (!p.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new IOException("OCR took longer than " + timeoutSeconds + " seconds");
            }
            byte[] text = out.get(5, TimeUnit.SECONDS);
            if (p.exitValue() != 0) {
                throw new IOException("OCR failed: " + new String(err.get(5, TimeUnit.SECONDS), StandardCharsets.UTF_8).strip());
            }
            return new String(text, StandardCharsets.UTF_8);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            p.destroyForcibly();
            throw new IOException("OCR interrupted", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IOException("Could not read OCR output", e);
        }
    }

    private static byte[] drain(InputStream s) {
        try (s; ByteArrayOutputStream b = new ByteArrayOutputStream()) {
            s.transferTo(b);
            return b.toByteArray();
        } catch (IOException e) {
            return new byte[0];
        }
    }
}
