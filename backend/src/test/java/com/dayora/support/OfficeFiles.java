package com.dayora.support;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** The smallest Word and PowerPoint files that are valid, written by hand so no Office library is needed. */
public final class OfficeFiles {

    private static final String XML = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>";
    private static final String REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String TYPES = "application/vnd.openxmlformats-officedocument.";

    private OfficeFiles() {
    }

    public static byte[] docx(String text) {
        return zip("word/document.xml", TYPES + "wordprocessingml.document.main+xml", Map.of("word/document.xml", XML
                + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body><w:p><w:r><w:t>"
                + text + "</w:t></w:r></w:p></w:body></w:document>"), "");
    }

    public static byte[] pptx(String text) {
        String ns = " xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\" xmlns:a=\""
                + "http://schemas.openxmlformats.org/drawingml/2006/main\" xmlns:r=\"" + REL + "\"";
        return zip("ppt/presentation.xml", TYPES + "presentationml.presentation.main+xml", Map.of(
                "ppt/presentation.xml", XML + "<p:presentation" + ns + "><p:sldIdLst><p:sldId id=\"256\" r:id=\"rId1\"/>"
                        + "</p:sldIdLst><p:sldSz cx=\"9144000\" cy=\"6858000\"/><p:notesSz cx=\"6858000\" cy=\"9144000\"/></p:presentation>",
                "ppt/_rels/presentation.xml.rels", XML + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                        + "<Relationship Id=\"rId1\" Type=\"" + REL + "/slide\" Target=\"slides/slide1.xml\"/></Relationships>",
                "ppt/slides/slide1.xml", XML + "<p:sld" + ns + "><p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/>"
                        + "<p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/><p:sp><p:nvSpPr><p:cNvPr id=\"2\" name=\"T\"/><p:cNvSpPr/>"
                        + "<p:nvPr/></p:nvSpPr><p:spPr/><p:txBody><a:bodyPr/><a:p><a:r><a:t>" + text
                        + "</a:t></a:r></a:p></p:txBody></p:sp></p:spTree></p:cSld></p:sld>"),
                "<Override PartName=\"/ppt/slides/slide1.xml\" ContentType=\"" + TYPES + "presentationml.slide+xml\"/>");
    }

    private static byte[] zip(String main, String mainType, Map<String, String> parts, String moreTypes) {
        Map<String, String> all = new LinkedHashMap<>();
        all.put("[Content_Types].xml", XML + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Override PartName=\"/" + main + "\" ContentType=\"" + mainType + "\"/>" + moreTypes + "</Types>");
        all.put("_rels/.rels", XML + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"" + REL + "/officeDocument\" Target=\"" + main + "\"/></Relationships>");
        all.putAll(parts);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Map.Entry<String, String> e : all.entrySet()) {
                zip.putNextEntry(new ZipEntry(e.getKey()));
                zip.write(e.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }
}
