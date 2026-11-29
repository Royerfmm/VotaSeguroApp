package com.votaseguro.voterregistry.adapter.in.web.imports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.votaseguro.voterregistry.application.port.in.ImportVotersUseCase.ImportRow;
import com.votaseguro.voterregistry.domain.exception.InvalidImportFileException;
import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class VoterFileReaderTest {

    private static final String HEADER = "cedula;nombres;apellidos;fecha_nacimiento;correo;codigo_parroquia;"
            + "calle_principal";

    private final VoterFileReader reader = new VoterFileReader();

    @Test
    void readsSemicolonCsvWithBomAndSkipsBlankLines() {
        String csv = "﻿" + HEADER + "\n1715034284;Ana;Torres;2004-05-17;ana@uce.edu.ec;170150;Av. America\n;;\n";

        List<ImportRow> rows = reader.read("votantes.csv", csv.getBytes(StandardCharsets.UTF_8), 10);

        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.line()).isEqualTo(2);
            assertThat(row.fields().nationalId()).isEqualTo("1715034284");
            assertThat(row.fields().mainStreet()).isEqualTo("Av. America");
        });
    }

    @Test
    void readsCommaTxtSavedByExcelInWindows1252WithAccentedHeaders() {
        String csv = "Cédula,Nombres,Apellidos,Fecha Nacimiento,Correo,Código Parroquia,Calle Principal\n"
                + "1715034284,José,Núñez,17/05/2004,jose@uce.edu.ec,170150,\"Av. 10 de Agosto, N24\"\n";

        List<ImportRow> rows = reader.read("VOTANTES.TXT", csv.getBytes(Charset.forName("windows-1252")), 10);

        assertThat(rows.getFirst().fields().firstName()).isEqualTo("José");
        assertThat(rows.getFirst().fields().lastName()).isEqualTo("Núñez");
        assertThat(rows.getFirst().fields().mainStreet()).isEqualTo("Av. 10 de Agosto, N24");
    }

    @Test
    void readsXlsxAndRestoresTheLeadingZeroOfNumericIds() throws Exception {
        byte[] content;
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet();
            String[] header = HEADER.split(";");
            Row first = sheet.createRow(0);
            for (int i = 0; i < header.length; i++) {
                first.createCell(i).setCellValue(header[i]);
            }
            Row data = sheet.createRow(1);
            data.createCell(0).setCellValue(912345675d);
            data.createCell(1).setCellValue("Carlos");
            data.createCell(2).setCellValue("Benitez");
            data.createCell(3).setCellValue("1988-07-02");
            data.createCell(4).setCellValue("c@uce.edu.ec");
            data.createCell(5).setCellValue(90150d);
            data.createCell(6).setCellValue("Av. Quito");
            workbook.write(output);
            content = output.toByteArray();
        }

        List<ImportRow> rows = reader.read("votantes.xlsx", content, 10);

        assertThat(rows.getFirst().fields().nationalId()).isEqualTo("0912345675");
        assertThat(rows.getFirst().fields().parishCode()).isEqualTo("90150");
    }

    @Test
    void templateCanBeReadBack() {
        VoterFileTemplate template = new VoterFileTemplate();

        assertThat(reader.read("t.csv", template.csv(), 10)).hasSize(1);
        assertThat(reader.read("t.xlsx", template.xlsx(), 10)).singleElement()
                .satisfies(row -> assertThat(row.fields().facultyCode()).isEqualTo("FICA"));
    }

    @Test
    void missingRequiredColumnsAreListed() {
        assertThatThrownBy(() -> reader.read("v.csv", "cedula;nombres\n1;2\n".getBytes(StandardCharsets.UTF_8), 10))
                .isInstanceOfSatisfying(InvalidImportFileException.class, ex -> {
                    assertThat(ex.code()).isEqualTo("IMPORT_FILE_INVALID");
                    assertThat(ex.missingColumns()).contains("apellidos", "correo", "codigo_parroquia");
                });
    }

    @Test
    void otherFileTypesAreRefused() {
        assertThatThrownBy(() -> reader.read("v.pdf", new byte[]{1}, 10))
                .isInstanceOfSatisfying(InvalidImportFileException.class,
                        ex -> assertThat(ex.code()).isEqualTo("UNSUPPORTED_FILE_TYPE"));
    }
}
