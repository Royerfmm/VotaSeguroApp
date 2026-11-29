package com.votaseguro.voterregistry.adapter.in.web.imports;

import com.votaseguro.voterregistry.application.port.in.ImportVotersUseCase.ImportRow;
import com.votaseguro.voterregistry.application.port.in.VoterFields;
import com.votaseguro.voterregistry.domain.exception.InvalidImportFileException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

/**
 * Reads voter rows from CSV or TXT (separated by ";" or ",", UTF-8 or Windows-1252, as Excel saves them) and
 * from XLSX (first sheet). The first row must hold the column headers. Blank rows are skipped.
 */
@Component
public class VoterFileReader {

    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");
    private static final DataFormatter FORMATTER = new DataFormatter(Locale.ROOT);

    public List<ImportRow> read(String fileName, byte[] content, int maxRows) {
        String extension = extension(fileName);
        List<List<String>> table = switch (extension) {
            case "csv", "txt" -> readDelimited(content, maxRows);
            case "xlsx" -> readWorkbook(content, maxRows);
            default -> throw new InvalidImportFileException("UNSUPPORTED_FILE_TYPE",
                    "Use a .csv, .txt or .xlsx file");
        };
        if (table.isEmpty()) {
            throw new InvalidImportFileException("IMPORT_FILE_INVALID", "The file is empty");
        }
        Map<Integer, VoterFileColumns> positions = VoterFileColumns.resolve(table.getFirst());
        List<String> missing = Arrays.stream(VoterFileColumns.values())
                .filter(VoterFileColumns::required)
                .filter(column -> !positions.containsValue(column))
                .map(VoterFileColumns::header)
                .toList();
        if (!missing.isEmpty()) {
            throw new InvalidImportFileException("IMPORT_FILE_INVALID",
                    "Required columns are missing: " + String.join(", ", missing), missing);
        }
        List<ImportRow> rows = new ArrayList<>();
        for (int index = 1; index < table.size(); index++) {
            List<String> cells = table.get(index);
            if (cells.stream().allMatch(cell -> cell == null || cell.isBlank())) {
                continue;
            }
            Map<VoterFileColumns, String> values = new EnumMap<>(VoterFileColumns.class);
            positions.forEach((position, column) ->
                    values.put(column, position < cells.size() ? cells.get(position) : null));
            rows.add(new ImportRow(index + 1, toFields(values)));
        }
        return rows;
    }

    private static VoterFields toFields(Map<VoterFileColumns, String> values) {
        String nationalId = values.get(VoterFileColumns.NATIONAL_ID);
        // Spreadsheets drop the leading zero of ids such as 0912345675 when the column is numeric.
        if (nationalId != null && nationalId.strip().matches("\\d{9}")) {
            nationalId = "0" + nationalId.strip();
        }
        return new VoterFields(nationalId, values.get(VoterFileColumns.FIRST_NAME),
                values.get(VoterFileColumns.LAST_NAME), values.get(VoterFileColumns.BIRTH_DATE),
                values.get(VoterFileColumns.EMAIL), values.get(VoterFileColumns.PHONE),
                values.get(VoterFileColumns.PARISH_CODE), values.get(VoterFileColumns.MAIN_STREET),
                values.get(VoterFileColumns.SECONDARY_STREET), values.get(VoterFileColumns.HOUSE_NUMBER),
                values.get(VoterFileColumns.ADDRESS_REFERENCE), values.get(VoterFileColumns.FACULTY_CODE));
    }

    private static List<List<String>> readDelimited(byte[] content, int maxRows) {
        String text = decode(content);
        String firstLine = text.lines().findFirst().orElse("");
        char delimiter = count(firstLine, ';') >= count(firstLine, ',') ? ';' : ',';
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setDelimiter(delimiter)
                .setIgnoreSurroundingSpaces(true)
                .setTrim(true)
                .get();
        List<List<String>> table = new ArrayList<>();
        try (Reader reader = new StringReader(text); CSVParser parser = CSVParser.parse(reader, format)) {
            for (CSVRecord record : parser) {
                if (table.size() > maxRows + 1) {
                    break;
                }
                table.add(record.toList());
            }
        } catch (IOException | IllegalStateException | IllegalArgumentException ex) {
            throw new InvalidImportFileException("IMPORT_FILE_INVALID", "The file cannot be read as CSV");
        }
        return table;
    }

    private static List<List<String>> readWorkbook(byte[] content, int maxRows) {
        try (InputStream input = new ByteArrayInputStream(content); Workbook workbook = new XSSFWorkbook(input)) {
            if (workbook.getNumberOfSheets() == 0) {
                return List.of();
            }
            Sheet sheet = workbook.getSheetAt(0);
            List<List<String>> table = new ArrayList<>();
            for (Row row : sheet) {
                if (table.size() > maxRows + 1) {
                    break;
                }
                List<String> cells = new ArrayList<>();
                for (int column = 0; column < Math.max(row.getLastCellNum(), 0); column++) {
                    cells.add(cellText(row.getCell(column)));
                }
                table.add(cells);
            }
            return table;
        } catch (IOException | RuntimeException ex) {
            throw new InvalidImportFileException("IMPORT_FILE_INVALID", "The file cannot be read as XLSX");
        }
    }

    private static String cellText(Cell cell) {
        if (cell == null) {
            return null;
        }
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType()
                : cell.getCellType();
        if (type == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            LocalDate date = cell.getLocalDateTimeCellValue().toLocalDate();
            return date.format(DateTimeFormatter.ISO_LOCAL_DATE);
        }
        if (type == CellType.NUMERIC) {
            double value = cell.getNumericCellValue();
            if (value == Math.rint(value) && Math.abs(value) < 1e15) {
                return String.valueOf((long) value);
            }
        }
        return FORMATTER.formatCellValue(cell);
    }

    private static String decode(byte[] content) {
        int offset = content.length >= 3 && (content[0] & 0xFF) == 0xEF && (content[1] & 0xFF) == 0xBB
                && (content[2] & 0xFF) == 0xBF ? 3 : 0;
        ByteBuffer bytes = ByteBuffer.wrap(content, offset, content.length - offset);
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(bytes)
                    .toString();
        } catch (CharacterCodingException notUtf8) {
            // Excel on Windows saves CSV in Windows-1252 (tildes and the letter enie).
            return new String(content, offset, content.length - offset, WINDOWS_1252);
        }
    }

    private static long count(String line, char character) {
        return line.chars().filter(c -> c == character).count();
    }

    private static String extension(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
