package com.votaseguro.voterregistry.adapter.in.web.imports;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

/**
 * Template files with the expected columns and one sample row, in CSV (";" separated, UTF-8 with BOM so Excel
 * shows the accents) and XLSX (text cells, so the leading zero of the cedula is kept).
 */
@Component
public class VoterFileTemplate {

    private static final List<String> SAMPLE = List.of("1715034284", "Ana Maria", "Torres Vega", "2004-05-17",
            "ana.torres@uce.edu.ec", "0991234567", "170150", "Av. America", "Av. Universitaria", "N24-15",
            "Frente a la Facultad de Ingenieria", "FICA");

    public byte[] csv() {
        String header = Arrays.stream(VoterFileColumns.values()).map(VoterFileColumns::header)
                .collect(Collectors.joining(";"));
        String content = "﻿" + header + "\r\n" + String.join(";", SAMPLE) + "\r\n";
        return content.getBytes(StandardCharsets.UTF_8);
    }

    public byte[] xlsx() {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("votantes");
            DataFormat format = workbook.createDataFormat();
            CellStyle text = workbook.createCellStyle();
            text.setDataFormat(format.getFormat("@"));
            CellStyle bold = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            bold.setFont(font);
            VoterFileColumns[] columns = VoterFileColumns.values();
            Row header = sheet.createRow(0);
            Row sample = sheet.createRow(1);
            for (int i = 0; i < columns.length; i++) {
                header.createCell(i).setCellValue(columns[i].header());
                header.getCell(i).setCellStyle(bold);
                sample.createCell(i).setCellValue(SAMPLE.get(i));
                sample.getCell(i).setCellStyle(text);
                sheet.setDefaultColumnStyle(i, text);
                sheet.setColumnWidth(i, 22 * 256);
            }
            workbook.write(output);
            return output.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
