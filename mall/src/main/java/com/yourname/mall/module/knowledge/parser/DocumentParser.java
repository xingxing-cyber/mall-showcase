package com.yourname.mall.module.knowledge.parser;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class DocumentParser {
    private static final int MAX_CHARS = 500_000;
    private static final int MAX_EXPANDED = 24 * 1024 * 1024;
    private static final int CHUNK = 500, OVERLAP = 50;

    /** 只有显式生成的、与文件内容无关的提示才可展示给管理员。 */
    public static class InvalidDocument extends RuntimeException {
        InvalidDocument(String message) { super(message); }
    }

    public static String parse(String name, byte[] bytes) {
        String type = name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
        try {
            String text = switch (type) {
                case "pdf" -> pdf(bytes);
                case "docx" -> docx(bytes);
                case "doc" -> {
                    try (var word = new HWPFDocument(new ByteArrayInputStream(bytes))) {
                        yield word.getRange().text().replace('\u0007','\n').replaceAll("[\\x00-\\x08\\x0E-\\x1F]", "");
                    }
                }
                case "md", "markdown", "txt" -> plain(bytes);
                default -> throw new InvalidDocument("不支持此文件格式");
            };
            text = text.replace("\r\n","\n").replace('\r','\n').replace('\f','\n').strip();
            if (text.isEmpty()) throw new InvalidDocument("未提取到正文。扫描件请先进行文字识别，再上传文本版");
            if (text.codePointCount(0,text.length())>MAX_CHARS) throw tooLong();
            return text;
        } catch (InvalidDocument e) {
            throw e;
        } catch (InvalidPasswordException e) {
            throw new InvalidDocument("请先解除 PDF 密码保护再上传");
        } catch (Exception e) {
            throw new InvalidDocument("解析失败，请确认文件格式正确、未加密且未损坏，或另存为 TXT 再上传");
        }
    }

    private static InvalidDocument tooLong() {
        return new InvalidDocument("正文超过 50 万字，请拆分后上传");
    }

    private static String plain(byte[] bytes) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            if (text.startsWith("\uFEFF")) text = text.substring(1);
            if (text.chars().noneMatch(c -> Character.isISOControl(c) && !Character.isWhitespace(c))
                    && !text.startsWith("%PDF-")) return text;
        } catch (java.nio.charset.CharacterCodingException ignored) { }
        throw new InvalidDocument("请上传 UTF-8 编码的纯文本或 Markdown 文件");
    }

    private static String pdf(byte[] bytes) throws IOException {
        if (!new String(bytes,0,Math.min(5,bytes.length),StandardCharsets.US_ASCII).equals("%PDF-")) {
            throw new InvalidDocument("文件不是有效的 PDF，请检查格式");
        }
        try (var pdf = Loader.loadPDF(bytes)) {
            if (!pdf.getCurrentAccessPermission().canExtractContent()) throw new InvalidDocument("该 PDF 不允许提取文字");
            if (pdf.getNumberOfPages()>300) throw new InvalidDocument("PDF 最多 300 页，请拆分后上传");
            StringBuilder result = new StringBuilder();
            new PDFTextStripper().writeText(pdf,new Writer() {
                public void write(char[] chars, int off, int len) {
                    if (result.length()+len>2*MAX_CHARS) throw tooLong();
                    result.append(chars,off,len);
                }
                public void flush() {}
                public void close() {}
            });
            return result.toString();
        }
    }

    private static String docx(byte[] bytes) throws Exception {
        // 限制整个遍历过程的展开量，包括到达正文前跳过的图片和附件。
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            byte[] buffer = new byte[8192];
            int expanded = 0, entries = 0;
            for (ZipEntry entry; (entry=zip.getNextEntry())!=null;) {
                if (++entries>2048) throw new InvalidDocument("Word 附件过多，请精简后上传");
                boolean body = entry.getName().equals("word/document.xml");
                var xml = body ? new ByteArrayOutputStream() : null;
                for (int n; (n=zip.read(buffer))!=-1;) {
                    if ((expanded+=n)>MAX_EXPANDED) throw new InvalidDocument("Word 解压后过大，请拆分或移除图片");
                    if (body) xml.write(buffer,0,n);
                }
                if (body) return wordXml(xml.toByteArray());
            }
        }
        throw new InvalidDocument("未找到 Word 正文，请检查文件格式或解除加密");
    }

    private static String wordXml(byte[] xml) throws Exception {
        var factory = XMLInputFactory.newDefaultFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD,false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES,false);
        var reader = factory.createXMLStreamReader(new ByteArrayInputStream(xml));
        StringBuilder text = new StringBuilder();
        try {
            while (reader.hasNext()) {
                int event = reader.next();
                if (event==XMLStreamConstants.DTD) throw new InvalidDocument("不支持含 DTD 的 Word 文件");
                if (event!=XMLStreamConstants.START_ELEMENT) continue;
                String ns = reader.getNamespaceURI();
                if (!"http://schemas.openxmlformats.org/wordprocessingml/2006/main".equals(ns)
                        && !"http://purl.oclc.org/ooxml/wordprocessingml/main".equals(ns)) continue;
                switch (reader.getLocalName()) {
                    case "t" -> text.append(reader.getElementText());
                    case "br", "p", "cr" -> text.append('\n');
                    case "tab" -> text.append('\t');
                }
                if (text.length()>2*MAX_CHARS) throw tooLong();
            }
            return text.toString();
        } finally {
            reader.close();
        }
    }

    private static final Pattern HEADING = Pattern.compile("^(#{1,6})\\s+(.{1,120})$");
    private static final Pattern QUESTION = Pattern.compile(
            "^(?:\\*\\*[^*]{1,180}[？?]\\*\\*|(?:[Qq]|问)\\s*[:：]|[^。！？?!]{1,120}[？?]$)");

    /** 标题作为上下文附在每条问答上。普通正文沿用原有切片，问答之间不重叠。 */
    public static List<String> split(String text) {
        var pieces = new ArrayList<String>();
        var body = new StringBuilder();
        String heading = "";
        boolean fenced = false;
        var lines = text.lines().iterator();
        while (lines.hasNext()) {
            String line = lines.next();
            String trimmed = line.strip();
            if (trimmed.startsWith("```")) fenced = !fenced;
            var title = HEADING.matcher(trimmed);
            if (!fenced && title.matches()) {
                if (!body.isEmpty()) flush(pieces,heading,body);
                else if (!heading.isEmpty() && !heading.startsWith("# ")) pieces.add(heading);
                heading = trimmed;
            } else {
                if (!fenced && QUESTION.matcher(trimmed).find()) flush(pieces,heading,body);
                if (!body.isEmpty()) body.append('\n');
                if (!body.isEmpty() || !trimmed.isEmpty()) body.append(line);
            }
            if (pieces.size()>5000) throw tooMany();
        }
        if (body.isEmpty() && !heading.isEmpty()) pieces.add(heading);
        else flush(pieces,heading,body);
        if (pieces.size()>5000) throw tooMany();
        return pieces;
    }

    private static InvalidDocument tooMany() {
        return new InvalidDocument("文档超过 5000 个片段，请拆分后上传");
    }

    private static void flush(List<String> pieces, String heading, StringBuilder body) {
        if (body.isEmpty()) return;
        String text = body.toString().strip();
        body.setLength(0);
        String prefix = heading.isEmpty() ? "" : heading+"\n";
        int limit = CHUNK-prefix.codePointCount(0,prefix.length());
        int[] points = text.codePoints().toArray();
        for (int start=0; start<points.length;) {
            int end = Math.min(start+limit,points.length);
            if (end<points.length) {
                for (int i=end; i>start+limit/2; i--) {
                    if ("\n。！？；.!?;".indexOf(points[i-1])>=0) {
                        end=i;
                        break;
                    }
                }
            }
            String piece = new String(points,start,end-start).strip();
            if (!piece.isEmpty()) pieces.add(prefix+piece);
            if (end==points.length) break;
            start=end-OVERLAP;
        }
    }
}

