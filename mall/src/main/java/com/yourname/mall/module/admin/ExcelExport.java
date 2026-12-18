package com.yourname.mall.module.admin;

import org.springframework.http.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import java.util.regex.Pattern;

/** 单工作表 XLSX。列采用白名单，外部文本一律写作 inlineStr，不交给 Excel 解析为公式。 */
public final class ExcelExport {
    private ExcelExport() {}
    private static final Pattern INVALID_XML = Pattern.compile("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\uFFFE\\uFFFF]");
    private static final String TYPES = "application/vnd.openxmlformats-officedocument.spreadsheetml.";
    private static final String REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";

    public static ResponseEntity<byte[]> file(String name, List<Map<String,Object>> rows, String... columns) {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            entry(zip,"[Content_Types].xml", """
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="%ssheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="%sworksheet+xml"/>
                </Types>""".formatted(TYPES,TYPES));
            entry(zip,"_rels/.rels",relation("officeDocument","xl/workbook.xml"));
            entry(zip,"xl/workbook.xml", """
                <workbook xmlns="%s" xmlns:r="%s"><sheets><sheet name="%s" sheetId="1" r:id="rId1"/></sheets></workbook>""".formatted(NS,REL,name));
            entry(zip,"xl/_rels/workbook.xml.rels",relation("worksheet","worksheets/sheet1.xml"));
            zip.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
            var out = new BufferedWriter(new OutputStreamWriter(zip,StandardCharsets.UTF_8));
            out.write("<worksheet xmlns=\""+NS+"\"><sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" state=\"frozen\"/></sheetView></sheetViews>");
            out.write("<cols><col min=\"1\" max=\""+columns.length/2+"\" width=\"24\" customWidth=\"1\"/></cols><sheetData>");
            out.write("<row>");
            for (int i=0; i<columns.length; i+=2) cell(out,columns[i]);
            out.write("</row>");
            for (var row : rows) {
                out.write("<row>");
                for (int i=1; i<columns.length; i+=2) cell(out,row.get(columns[i]));
                out.write("</row>");
            }
            out.write("</sheetData></worksheet>");
            out.flush();
        } catch (IOException ex) { throw new UncheckedIOException(ex); }
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(TYPES+"sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(name+".xlsx",StandardCharsets.UTF_8).build().toString())
                .cacheControl(CacheControl.noStore()).body(bytes.toByteArray());
    }

    private static void cell(Writer out, Object value) throws IOException {
        if (value instanceof Number) {
            out.write("<c><v>"+value+"</v></c>");
            return;
        }
        String text = INVALID_XML.matcher(Objects.toString(value, "")).replaceAll("")
                .replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
        out.write("<c t=\"inlineStr\"><is><t xml:space=\"preserve\">"+text+"</t></is></c>");
    }

    private static void entry(ZipOutputStream zip,String path,String xml) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(xml.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
    private static String relation(String type,String target) {
        return """
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="%s/%s" Target="%s"/>
            </Relationships>""".formatted(REL,type,target);
    }
}
