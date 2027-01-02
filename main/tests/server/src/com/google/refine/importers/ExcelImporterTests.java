/*

Copyright 2011, 2022 Thomas F. Morris, OpenRefine developers
All rights reserved.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are
met:

    * Redistributions of source code must retain the above copyright
notice, this list of conditions and the following disclaimer.
    * Redistributions in binary form must reproduce the above
copyright notice, this list of conditions and the following disclaimer
in the documentation and/or other materials provided with the
distribution.
    * Neither the name of Google Inc. nor the names of its
contributors may be used to endorse or promote products derived from
this software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
"AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT
LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR
A PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT
OWNER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL,
SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT
LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,           
DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY           
THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
(INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.

*/

package com.google.refine.importers;

import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Serializable;
import java.io.UncheckedIOException;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.apache.commons.io.FileUtils;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.LoggerFactory;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.BeforeTest;
import org.testng.annotations.Test;

import com.google.refine.model.Project;
import com.google.refine.util.JSONUtilities;
import com.google.refine.util.ParsingUtilities;

public class ExcelImporterTests extends ImporterTest {

    private static final int SHEETS = 3;
    private static final int ROWS = 4;
    private static final String DATE_TIME_FORMAT = "yyyy-MM-dd HH:mm";
    private static final String DATE_FORMAT = "yyyy-MM-dd";
    private static final String LEADING_ZERO_FORMAT = "0000";
    private static final String INTEGER_FORMAT = "#,###";
    private static final String CURRENCY_FORMAT = "$#,###.00";
    private static final String FLOAT_FORMAT = "###.00%";
    // NOTE: Apache POI is limited in its number formatting to what Java DecimalFormatter supports, plus a few
    // special implementations. The string below matches the special phone number formatter which they've implemented
    private static final String OTHER_FORMAT = "###\\-####;\\(###\\)\\ ###\\-####";

    // Apache POI rounds to whole seconds, even when they are hidden by the format. This can cause the minute to round
    // up too, so we truncate to whole seconds
    private static final LocalDateTime NOW = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
    private static final String NOW_STRING = NOW.format(DateTimeFormatter.ofPattern(DATE_TIME_FORMAT));
    private static final OffsetDateTime EXPECTED_DATE_TIME = NOW.atZone(ZoneId.systemDefault())
            .toOffsetDateTime();
    private static final String EXPECTED_DATE = NOW_STRING.substring(0, 10);

    private static final File xlsFile = createSpreadsheet(false, NOW);
    private static final File xlsxFile = createSpreadsheet(true, NOW);

    private static final File xlsFileWithMultiSheets = createSheetsWithDifferentColumns(false);
    private static final File xlsxFileWithMultiSheets = createSheetsWithDifferentColumns(true);

    @Override
    @BeforeTest
    public void init() {
        logger = LoggerFactory.getLogger(this.getClass());
    }

    // System Under Test
    ExcelImporter SUT = null;

    @Override
    @BeforeMethod
    public void setUp() {
        super.setUp();
        SUT = new ExcelImporter();
    }

    @Override
    @AfterMethod
    public void tearDown() {
        SUT = null;
        super.tearDown();
    }

    // ---------------------read tests------------------------
    @Test
    public void readXls() throws IOException {

        ArrayNode sheets = ParsingUtilities.mapper.createArrayNode();
        sheets.add(ParsingUtilities.mapper
                .readTree("{name: \"file-source#Test Sheet 0\", fileNameAndSheetIndex: \"file-source#0\", rows: 31, selected: true}"));
        whenGetArrayOption("sheets", options, sheets);

        whenGetIntegerOption("ignoreLines", options, 0);
        whenGetIntegerOption("headerLines", options, 0);
        whenGetIntegerOption("skipDataLines", options, 0);
        whenGetIntegerOption("limit", options, -1);
        whenGetBooleanOption("storeBlankCellsAsNulls", options, true);

        InputStream stream = new FileInputStream(xlsFile);

        parseOneFile(SUT, stream);

        Project expectedProject = createProject(
                new String[] { numberedColumn(1), numberedColumn(2), numberedColumn(3), numberedColumn(4), numberedColumn(5),
                        numberedColumn(6), numberedColumn(7), numberedColumn(8), numberedColumn(9), numberedColumn(10), numberedColumn(11),
                        numberedColumn(12), numberedColumn(13) },
                new Serializable[][] {
                        { 0L, true, null, EXPECTED_DATE_TIME, " Row 0 Col 5", null, 0L, 0L, 0.0, "0000", "(617) 235-1322", EXPECTED_DATE,
                                1234.56 },
                        { 1.1, false, null, EXPECTED_DATE_TIME, " Row 1 Col 5", null, 1L, 1L, 1.0, "0001", "(617) 235-1322", EXPECTED_DATE,
                                1234.56 },
                        { 2.2, true, null, EXPECTED_DATE_TIME, " Row 2 Col 5", null, 2L, 2L, 2.0, "0002", "(617) 235-1322", EXPECTED_DATE,
                                1234.56 },
                        { 3.3, false, null, EXPECTED_DATE_TIME, " Row 3 Col 5", null, 3L, 3L, 3.0, "0003", "(617) 235-1322", EXPECTED_DATE,
                                1234.56 },
                });
        assertProjectEquals(project, expectedProject);

        verify(options, times(1)).get("ignoreLines");
        verify(options, times(1)).get("headerLines");
        verify(options, times(1)).get("skipDataLines");
        verify(options, times(1)).get("limit");
        verify(options, times(1)).get("storeBlankCellsAsNulls");
    }

    @Test
    public void readXlsx() throws IOException {

        ArrayNode sheets = ParsingUtilities.mapper.createArrayNode();
        sheets.add(ParsingUtilities.mapper
                .readTree("{name: \"file-source#Test Sheet 0\", fileNameAndSheetIndex: \"file-source#0\", rows: 31, selected: true}"));
        whenGetArrayOption("sheets", options, sheets);

        whenGetIntegerOption("ignoreLines", options, 0);
        whenGetIntegerOption("headerLines", options, 0);
        whenGetIntegerOption("skipDataLines", options, 0);
        whenGetIntegerOption("limit", options, -1);
        whenGetBooleanOption("storeBlankCellsAsNulls", options, true);

        InputStream stream = new FileInputStream(xlsxFile);

        parseOneFile(SUT, stream);

        Project expectedProject = createProject(
                new String[] { numberedColumn(1), numberedColumn(2), numberedColumn(3), numberedColumn(4), numberedColumn(5),
                        numberedColumn(6), numberedColumn(7), numberedColumn(8), numberedColumn(9), numberedColumn(10), numberedColumn(11),
                        numberedColumn(12), numberedColumn(13) },
                new Serializable[][] {
                        { 0L, true, null, EXPECTED_DATE_TIME, " Row 0 Col 5", null, 0L, 0L, 0.0, "0000", "(617) 235-1322", EXPECTED_DATE,
                                1234.56 },
                        { 1.1, false, null, EXPECTED_DATE_TIME, " Row 1 Col 5", null, 1L, 1L, 1.0, "0001", "(617) 235-1322", EXPECTED_DATE,
                                1234.56 },
                        { 2.2, true, null, EXPECTED_DATE_TIME, " Row 2 Col 5", null, 2L, 2L, 2.0, "0002", "(617) 235-1322", EXPECTED_DATE,
                                1234.56 },
                        { 3.3, false, null, EXPECTED_DATE_TIME, " Row 3 Col 5", null, 3L, 3L, 3.0, "0003", "(617) 235-1322", EXPECTED_DATE,
                                1234.56 },
                });
        assertProjectEquals(project, expectedProject);

        verify(options, times(1)).get("ignoreLines");
        verify(options, times(1)).get("headerLines");
        verify(options, times(1)).get("skipDataLines");
        verify(options, times(1)).get("limit");
        verify(options, times(1)).get("storeBlankCellsAsNulls");
    }

    @Test
    public void readXlsxAsText() throws IOException {

        ArrayNode sheets = ParsingUtilities.mapper.createArrayNode();
        sheets.add(ParsingUtilities.mapper
                .readTree("{name: \"file-source#Test Sheet 0\", fileNameAndSheetIndex: \"file-source#0\", rows: 31, selected: true}"));
        whenGetArrayOption("sheets", options, sheets);

        whenGetIntegerOption("ignoreLines", options, 0);
        whenGetIntegerOption("headerLines", options, 0);
        whenGetIntegerOption("skipDataLines", options, 0);
        whenGetIntegerOption("limit", options, -1);
        whenGetBooleanOption("storeBlankCellsAsNulls", options, true);
        whenGetBooleanOption("forceText", options, true);

        InputStream stream = new FileInputStream(xlsxFile);

        parseOneFile(SUT, stream);

        final DecimalFormat decimalFormat = (DecimalFormat) NumberFormat.getNumberInstance(Locale.getDefault());
        decimalFormat.applyPattern("0.00");
        final NumberFormat numberFormat = DecimalFormat.getInstance(Locale.getDefault());
        String expectedCurrency = "$" + numberFormat.format(1234.56);
        // TODO this currently renders ",00" in a French locale, which is a bug: it should be "0,00"
        String expectedBuggyCell = (String) project.rows.get(0).cells.get(8).value;

        Project expectedProject = createProject(
                new String[] { numberedColumn(1), numberedColumn(2), numberedColumn(3), numberedColumn(4), numberedColumn(5),
                        numberedColumn(6), numberedColumn(7), numberedColumn(8), numberedColumn(9), numberedColumn(10), numberedColumn(11),
                        numberedColumn(12), numberedColumn(13) },
                new Serializable[][] {
                        { numberFormat.format(0.0), "TRUE", null, NOW_STRING, " Row 0 Col 5", "", "0", "0", expectedBuggyCell, "0000",
                                "(617) 235-1322", EXPECTED_DATE, expectedCurrency },
                        { numberFormat.format(1.1), "FALSE", null, NOW_STRING, " Row 1 Col 5", "", "1", "1",
                                decimalFormat.format(100.0) + "%", "0001", "(617) 235-1322", EXPECTED_DATE, expectedCurrency },
                        { numberFormat.format(2.2), "TRUE", null, NOW_STRING, " Row 2 Col 5", "", "2", "2",
                                decimalFormat.format(200.0) + "%", "0002", "(617) 235-1322", EXPECTED_DATE, expectedCurrency },
                        { numberFormat.format(3.3), "FALSE", null, NOW_STRING, " Row 3 Col 5", "", "3", "3",
                                decimalFormat.format(300.0) + "%", "0003", "(617) 235-1322", EXPECTED_DATE, expectedCurrency },
                });
        assertProjectEquals(project, expectedProject);

        verify(options, times(1)).get("ignoreLines");
        verify(options, times(1)).get("headerLines");
        verify(options, times(1)).get("skipDataLines");
        verify(options, times(1)).get("limit");
        verify(options, times(1)).get("storeBlankCellsAsNulls");
    }

    @Test
    public void readExcel95() {

        InputStream stream = ClassLoader.getSystemResourceAsStream("excel95.xls");

        // We don't support Excel 95, but make sure we get an exception back
        assertEquals(parseOneFileAndReturnExceptions(SUT, stream).size(), 1);
    }

    @Test
    public void readExcelDates() throws IOException {
        ArrayNode sheets = ParsingUtilities.mapper.createArrayNode();
        sheets.add(ParsingUtilities.mapper
                .readTree("{name: \"file-source#Test Sheet 0\", fileNameAndSheetIndex: \"file-source#0\", rows: 31, selected: true}"));
        whenGetArrayOption("sheets", options, sheets);

        whenGetIntegerOption("ignoreLines", options, 0);
        whenGetIntegerOption("headerLines", options, 0);
        whenGetIntegerOption("skipDataLines", options, 0);
        whenGetIntegerOption("limit", options, -1);
        whenGetBooleanOption("storeBlankCellsAsNulls", options, true);

        InputStream stream = ClassLoader.getSystemResourceAsStream("dates.xls");

        parseOneFile(SUT, stream);

        Project expectedProject = createProject(
                new String[] { numberedColumn(1), numberedColumn(2), numberedColumn(3), numberedColumn(4) },
                new Serializable[][] {
                        // The original value reads 2021-04-18 in the Excel file.
                        // We make sure it is not shifted by a day because of timezone handling
                        { "2021-04-18", null, null, null },
                        // Same, with 2021-01-01 (in winter / no DST)
                        { "2021-01-01", null, null, null },
                        // TODO those null rows should probably not be created (and similarly for the null columns)?
                        { null, null, null, null },
                        { null, null, null, null },
                        { null, null, null, null },
                });
        assertProjectEquals(project, expectedProject);
    }

    @Test
    public void readMultiSheetXls() throws IOException {

        ArrayNode sheets = ParsingUtilities.mapper.createArrayNode();
        sheets.add(ParsingUtilities.mapper
                .readTree("{name: \"file-source#Test Sheet 0\", fileNameAndSheetIndex: \"file-source#0\", rows: 31, selected: true}"));
        sheets.add(ParsingUtilities.mapper
                .readTree("{name: \"file-source#Test Sheet 1\", fileNameAndSheetIndex: \"file-source#1\", rows: 31, selected: true}"));
        sheets.add(ParsingUtilities.mapper
                .readTree("{name: \"file-source#Test Sheet 2\", fileNameAndSheetIndex: \"file-source#2\", rows: 31, selected: true}"));
        whenGetArrayOption("sheets", options, sheets);

        whenGetIntegerOption("ignoreLines", options, 0);
        whenGetIntegerOption("headerLines", options, 0);
        whenGetIntegerOption("skipDataLines", options, 0);
        whenGetIntegerOption("limit", options, -1);
        whenGetBooleanOption("storeBlankCellsAsNulls", options, true);

        InputStream stream = new FileInputStream(xlsFileWithMultiSheets);

        parseOneFile(SUT, stream);

        Project expectedProject = createProject(
                new String[] { numberedColumn(1), numberedColumn(2), numberedColumn(3), numberedColumn(4), numberedColumn(5),
                        numberedColumn(6), numberedColumn(7), numberedColumn(8), numberedColumn(9), numberedColumn(10), numberedColumn(11),
                        numberedColumn(12), numberedColumn(13), numberedColumn(14), numberedColumn(15) },
                new Serializable[][] {
                        { 0L, true, null, EXPECTED_DATE_TIME, " Row 0 Col 5", null, 0L, 0L, 0.0, "0000", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, null, null },
                        { 1.1, false, null, EXPECTED_DATE_TIME, " Row 1 Col 5", null, 1L, 1L, 1.0, "0001", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, null, null },
                        { 2.2, true, null, EXPECTED_DATE_TIME, " Row 2 Col 5", null, 2L, 2L, 2.0, "0002", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, null, null },
                        { 3.3, false, null, EXPECTED_DATE_TIME, " Row 3 Col 5", null, 3L, 3L, 3.0, "0003", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, null, null },
                        { 0L, true, null, EXPECTED_DATE_TIME, " Row 0 Col 5", null, 0L, 0L, 0.0, "0000", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 1L, null },
                        { 1.1, false, null, EXPECTED_DATE_TIME, " Row 1 Col 5", null, 1L, 1L, 1.0, "0001", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 1L, null },
                        { 2.2, true, null, EXPECTED_DATE_TIME, " Row 2 Col 5", null, 2L, 2L, 2.0, "0002", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 1L, null },
                        { 3.3, false, null, EXPECTED_DATE_TIME, " Row 3 Col 5", null, 3L, 3L, 3.0, "0003", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 1L, null },
                        { 0L, true, null, EXPECTED_DATE_TIME, " Row 0 Col 5", null, 0L, 0L, 0.0, "0000", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 2L, 3L },
                        { 1.1, false, null, EXPECTED_DATE_TIME, " Row 1 Col 5", null, 1L, 1L, 1.0, "0001", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 2L, 3L },
                        { 2.2, true, null, EXPECTED_DATE_TIME, " Row 2 Col 5", null, 2L, 2L, 2.0, "0002", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 2L, 3L },
                        { 3.3, false, null, EXPECTED_DATE_TIME, " Row 3 Col 5", null, 3L, 3L, 3.0, "0003", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 2L, 3L },
                });
        assertProjectEquals(project, expectedProject);

        // We will read SHEETS sheets from created xls file.
        verify(options, times(SHEETS)).get("ignoreLines");
        verify(options, times(SHEETS)).get("headerLines");
        verify(options, times(SHEETS)).get("skipDataLines");
        verify(options, times(SHEETS)).get("limit");
        verify(options, times(SHEETS)).get("storeBlankCellsAsNulls");
    }

    @Test
    public void readMultiSheetXlsx() throws IOException {

        ArrayNode sheets = ParsingUtilities.mapper.createArrayNode();
        sheets.add(ParsingUtilities.mapper
                .readTree("{name: \"file-source#Test Sheet 0\", fileNameAndSheetIndex: \"file-source#0\", rows: 31, selected: true}"));
        sheets.add(ParsingUtilities.mapper
                .readTree("{name: \"file-source#Test Sheet 1\", fileNameAndSheetIndex: \"file-source#1\", rows: 31, selected: true}"));
        sheets.add(ParsingUtilities.mapper
                .readTree("{name: \"file-source#Test Sheet 2\", fileNameAndSheetIndex: \"file-source#2\", rows: 31, selected: true}"));
        whenGetArrayOption("sheets", options, sheets);

        whenGetIntegerOption("ignoreLines", options, 0);
        whenGetIntegerOption("headerLines", options, 0);
        whenGetIntegerOption("skipDataLines", options, 0);
        whenGetIntegerOption("limit", options, -1);
        whenGetBooleanOption("storeBlankCellsAsNulls", options, true);

        InputStream stream = new FileInputStream(xlsxFileWithMultiSheets);

        parseOneFile(SUT, stream);

        Project expectedProject = createProject(
                new String[] { numberedColumn(1), numberedColumn(2), numberedColumn(3), numberedColumn(4), numberedColumn(5),
                        numberedColumn(6), numberedColumn(7), numberedColumn(8), numberedColumn(9), numberedColumn(10), numberedColumn(11),
                        numberedColumn(12), numberedColumn(13), numberedColumn(14), numberedColumn(15) },
                new Serializable[][] {
                        { 0L, true, null, EXPECTED_DATE_TIME, " Row 0 Col 5", null, 0L, 0L, 0.0, "0000", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, null, null },
                        { 1.1, false, null, EXPECTED_DATE_TIME, " Row 1 Col 5", null, 1L, 1L, 1.0, "0001", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, null, null },
                        { 2.2, true, null, EXPECTED_DATE_TIME, " Row 2 Col 5", null, 2L, 2L, 2.0, "0002", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, null, null },
                        { 3.3, false, null, EXPECTED_DATE_TIME, " Row 3 Col 5", null, 3L, 3L, 3.0, "0003", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, null, null },
                        { 0L, true, null, EXPECTED_DATE_TIME, " Row 0 Col 5", null, 0L, 0L, 0.0, "0000", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 1L, null },
                        { 1.1, false, null, EXPECTED_DATE_TIME, " Row 1 Col 5", null, 1L, 1L, 1.0, "0001", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 1L, null },
                        { 2.2, true, null, EXPECTED_DATE_TIME, " Row 2 Col 5", null, 2L, 2L, 2.0, "0002", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 1L, null },
                        { 3.3, false, null, EXPECTED_DATE_TIME, " Row 3 Col 5", null, 3L, 3L, 3.0, "0003", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 1L, null },
                        { 0L, true, null, EXPECTED_DATE_TIME, " Row 0 Col 5", null, 0L, 0L, 0.0, "0000", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 2L, 3L },
                        { 1.1, false, null, EXPECTED_DATE_TIME, " Row 1 Col 5", null, 1L, 1L, 1.0, "0001", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 2L, 3L },
                        { 2.2, true, null, EXPECTED_DATE_TIME, " Row 2 Col 5", null, 2L, 2L, 2.0, "0002", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 2L, 3L },
                        { 3.3, false, null, EXPECTED_DATE_TIME, " Row 3 Col 5", null, 3L, 3L, 3.0, "0003", "(617) 235-1322", EXPECTED_DATE,
                                1234.56, 2L, 3L },
                });
        assertProjectEquals(project, expectedProject);

        // We will read SHEETS sheets from created xls file.
        verify(options, times(SHEETS)).get("ignoreLines");
        verify(options, times(SHEETS)).get("headerLines");
        verify(options, times(SHEETS)).get("skipDataLines");
        verify(options, times(SHEETS)).get("limit");
        verify(options, times(SHEETS)).get("storeBlankCellsAsNulls");
    }

    // ---------------------delete blank columns------------------------

    @Test
    public void testDeleteBlankColumns() throws IOException {
        ObjectNode options = ParsingUtilities.mapper.createObjectNode();
        ArrayNode sheets = ParsingUtilities.mapper.createArrayNode();
        sheets.add(ParsingUtilities.mapper
                .readTree("{name: \"file-source#Test Sheet 0\", fileNameAndSheetIndex: \"file-source#0\", rows: 31, selected: true}"));

        JSONUtilities.safePut(options, "sheets", sheets);
        JSONUtilities.safePut(options, "ignoreLines", 0);
        JSONUtilities.safePut(options, "headerLines", 0);
        JSONUtilities.safePut(options, "skipDataLines", 1);
        JSONUtilities.safePut(options, "limit", -1);

        // This will mock the situation of deleting empty columns(col6)
        JSONUtilities.safePut(options, "storeBlankCellsAsNulls", false);
        JSONUtilities.safePut(options, "storeBlankColumns", false);

        String filename = "file-source"; // needs to be the same as specified in `options.sheets`
        List<ObjectNode> fileRecords = prepareFileRecords(xlsxFile, filename);
        ObjectNode optionsSpy = spy(options); // wrap options in a spy, so we can verify method calls afterwards
        parse(SUT, fileRecords, optionsSpy);

        // We should have two less than the start due to empty columns being skipped
        assertEquals(project.columnModel.columns.size(), 11);
        // NOTE: we need to redirect through the column model because the rows will still have empty cells
        assertEquals(project.rows.get(1).getCellValue(project.columnModel.columns.get(1).getCellIndex()), true);
        assertEquals(project.rows.get(1).getCellValue(project.columnModel.columns.get(2).getCellIndex()), EXPECTED_DATE_TIME);

        // why times 2?
        // since options are not mocked, we are calling `JsonUtilities.getInt`
        // which in turn calls `JsonNode.get` directly and via `JsonNode.has` once more indirectly
        int numberOfExpectedInvocations = sheets.size() * 2;
        verify(optionsSpy, times(numberOfExpectedInvocations)).get("ignoreLines");
        verify(optionsSpy, times(numberOfExpectedInvocations)).get("headerLines");
        verify(optionsSpy, times(numberOfExpectedInvocations)).get("skipDataLines");
        verify(optionsSpy, times(numberOfExpectedInvocations)).get("limit");
        verify(optionsSpy, times(numberOfExpectedInvocations)).get("storeBlankCellsAsNulls");
        verify(optionsSpy, times(numberOfExpectedInvocations)).get("storeBlankColumns");
    }

    @Test
    public void testDeleteBlankColumnsFromMiddlePositions() throws IOException {
        String filename = "excel-test-file-with-empty-column.xslx";
        List<ObjectNode> fileRecords = prepareFileRecords(xlsxFile, filename);

        ObjectNode options = ParsingUtilities.mapper.createObjectNode();
        ArrayNode sheets = ParsingUtilities.mapper.createArrayNode();
        sheets.add(ParsingUtilities.mapper.readTree(
                String.format("{name: \"%s#Test Sheet 0\", "
                        + "fileNameAndSheetIndex: \"%s#0\", "
                        + "rows: 31, "
                        + "selected: true}",
                        filename, filename)));
        JSONUtilities.safePut(options, "sheets", sheets);

        JSONUtilities.safePut(options, "ignoreLines", 0);
        JSONUtilities.safePut(options, "limit", -1);
        JSONUtilities.safePut(options, "headerLines", 0);
        JSONUtilities.safePut(options, "skipDataLines", 1);
        JSONUtilities.safePut(options, "storeBlankCellsAsNulls", false); // col(6) included with empty strings
        JSONUtilities.safePut(options, "storeBlankColumns", false); // delete empty columns

        parse(SUT, fileRecords, options);

        // We should have two less than the start due to empty column being skipped (3 and 6)
        assertEquals(project.columnModel.columns.size(), 11);
        assertFalse(project.columnModel.getColumnNames().contains(numberedColumn(3))); // see createDataRow
        assertEquals(project.rows.get(1).getCellValue(project.columnModel.columns.get(1).getCellIndex()), true);
        assertEquals(project.rows.get(1).getCellValue(project.columnModel.columns.get(2).getCellIndex()), EXPECTED_DATE_TIME);
        assertFalse(project.columnModel.getColumnNames().contains(numberedColumn(6))); // see createDataRow
        assertEquals(project.rows.get(1).getCellValue(project.columnModel.columns.get(3).getCellIndex()), " Row 2 Col 5");
        assertEquals(project.rows.get(1).getCellValue(project.columnModel.columns.get(4).getCellIndex()), 2L);
    }

    @Test
    public void testDeleteBlankColumnsAfterCheckingAllFiles() throws IOException {
        // same multi-sheet file with different name, so parseOneFile gets called several times
        // difference in columns is not between files, but between selected sheets, see below
        String filename1 = "multi-sheet-file-with-extra-columns-1.xslx";
        List<ObjectNode> fileRecords = prepareFileRecords(xlsxFileWithMultiSheets, filename1);
        String filename2 = "multi-sheet-file-with-extra-columns-2.xslx";
        fileRecords.addAll(prepareFileRecords(xlsxFileWithMultiSheets, filename2));

        ObjectNode options = ParsingUtilities.mapper.createObjectNode();

        // xlsxFileWithMultiSheets should have one extra column in sheet 1 that sheet 0 does not have
        ArrayNode sheets = ParsingUtilities.mapper.createArrayNode();
        sheets.add(ParsingUtilities.mapper.readTree(
                String.format("{name: \"%s#Test Sheet 1\", "
                        + "fileNameAndSheetIndex: \"%s#1\", "
                        + "rows: 31, "
                        + "selected: true}",
                        filename1, filename1)));
        sheets.add(ParsingUtilities.mapper.readTree(
                String.format("{name: \"%s#Test Sheet 0\", "
                        + "fileNameAndSheetIndex: \"%s#0\", "
                        + "rows: 31, "
                        + "selected: true}",
                        filename2, filename2)));
        JSONUtilities.safePut(options, "sheets", sheets);

        JSONUtilities.safePut(options, "ignoreLines", 0);
        JSONUtilities.safePut(options, "limit", -1);
        JSONUtilities.safePut(options, "headerLines", 0);
        JSONUtilities.safePut(options, "storeBlankCellsAsNulls", false);
        JSONUtilities.safePut(options, "storeBlankColumns", false); // delete empty columns

        parse(SUT, fileRecords, options);

        // the empty columns should still be removed, but extra column from sheet 1 should be included
        assertEquals(project.columnModel.columns.size(), 12);
        assertFalse(project.columnModel.getColumnNames().contains(numberedColumn(3))); // see createDataRow
        assertFalse(project.columnModel.getColumnNames().contains(numberedColumn(6))); // see createDataRow
        assertTrue(project.columnModel.getColumnNames().contains(numberedColumn(14)));
    }

    @Test
    public void testDeleteBlankColumnsButKeepFileNameColumn() throws IOException {
        String filename = "excel-test-file-with-empty-column.xslx";
        List<ObjectNode> fileRecords = prepareFileRecords(xlsxFile, filename);

        ObjectNode options = ParsingUtilities.mapper.createObjectNode();

        ArrayNode sheets = ParsingUtilities.mapper.createArrayNode();
        sheets.add(ParsingUtilities.mapper.readTree(
                String.format("{name: \"%s#Test Sheet 0\", "
                        + "fileNameAndSheetIndex: \"%s#0\", "
                        + "rows: 31, "
                        + "selected: true}",
                        filename, filename)));
        JSONUtilities.safePut(options, "sheets", sheets);

        JSONUtilities.safePut(options, "ignoreLines", 0);
        JSONUtilities.safePut(options, "limit", -1);
        JSONUtilities.safePut(options, "headerLines", 0);
        JSONUtilities.safePut(options, "storeBlankCellsAsNulls", false);
        JSONUtilities.safePut(options, "storeBlankColumns", false); // delete empty columns
        JSONUtilities.safePut(options, "includeFileSources", true);

        parse(SUT, fileRecords, options);

        // We should have two less than the start due to empty columns being skipped + one for File
        assertEquals(project.columnModel.columns.size(), 12);
        assertFalse(project.columnModel.getColumnNames().contains(numberedColumn(3)));
        assertFalse(project.columnModel.getColumnNames().contains(numberedColumn(6)));
        assertTrue(project.columnModel.getColumnNames().contains("File"));
        // check entries
        int fileColumnIndex = project.columnModel.getColumnIndexByName("File");
        assertTrue(project.rows.stream().allMatch(row -> filename.equals(row.getCell(fileColumnIndex).value)));
    }

    @Test
    public void testFileSourceColumnKeepsDataColumnWithSameName() throws IOException {
        List<ObjectNode> fileRecords = new ArrayList<>();
        ArrayNode sheets = ParsingUtilities.mapper.createArrayNode();
        for (String filename : List.of("a.xlsx", "b.xlsx")) {
            File file = new File(job.getRawDataDir(), filename);
            try (Workbook wb = new XSSFWorkbook(); OutputStream out = new FileOutputStream(file)) {
                Sheet sheet = wb.createSheet("Sheet1");
                sheet.createRow(0).createCell(0).setCellValue("File");
                sheet.createRow(1).createCell(0).setCellValue("my value in " + filename);
                wb.write(out);
            }
            fileRecords.add(ParsingUtilities.evaluateJsonStringToObjectNode(
                    String.format("{\"fileName\": \"%s\", \"location\": \"%s\"}", filename, filename)));
            sheets.add(ParsingUtilities.evaluateJsonStringToObjectNode(
                    String.format("{\"fileNameAndSheetIndex\": \"%s#0\", \"selected\": true}", filename)));
        }

        ObjectNode options = ParsingUtilities.mapper.createObjectNode();
        JSONUtilities.safePut(options, "sheets", sheets);
        JSONUtilities.safePut(options, "headerLines", 1);
        JSONUtilities.safePut(options, "includeFileSources", true);

        parse(SUT, fileRecords, options);

        assertEquals(project.columnModel.getColumnNames(), List.of("File2", "File"));
        assertEquals(project.rows.size(), 2);
        assertEquals(project.rows.get(0).getCellValue(0), "a.xlsx");
        assertEquals(project.rows.get(0).getCellValue(1), "my value in a.xlsx");
        assertEquals(project.rows.get(1).getCellValue(0), "b.xlsx");
        assertEquals(project.rows.get(1).getCellValue(1), "my value in b.xlsx");
    }

    private static File createSpreadsheet(boolean xml, LocalDateTime date) {

        final Workbook wb = xml ? new XSSFWorkbook() : new HSSFWorkbook();
        DataFormat dataFormat = wb.createDataFormat();

        CellStyle dateTimeStyle = wb.createCellStyle();
        dateTimeStyle.setDataFormat(dataFormat.getFormat(DATE_TIME_FORMAT));

        CellStyle dateStyle = wb.createCellStyle();
        dateStyle.setDataFormat(dataFormat.getFormat(DATE_FORMAT));

        CellStyle intStyle = wb.createCellStyle();
        intStyle.setDataFormat(dataFormat.getFormat(INTEGER_FORMAT));

        CellStyle floatStyle = wb.createCellStyle();
        floatStyle.setDataFormat(dataFormat.getFormat(FLOAT_FORMAT));

        CellStyle zeroStyle = wb.createCellStyle();
        zeroStyle.setDataFormat(dataFormat.getFormat(LEADING_ZERO_FORMAT));

        CellStyle otherStyle = wb.createCellStyle();
        otherStyle.setDataFormat(dataFormat.getFormat(OTHER_FORMAT));

        CellStyle currencyStyle = wb.createCellStyle();
        currencyStyle.setDataFormat(dataFormat.getFormat(CURRENCY_FORMAT));

        for (int s = 0; s < SHEETS; s++) {
            Sheet sheet = wb.createSheet("Test Sheet " + s);
            for (int row = 0; row < ROWS; row++) {
                createDataRow(sheet, row, date, dateTimeStyle, dateStyle, intStyle, floatStyle, zeroStyle, otherStyle, currencyStyle, 0);
            }
        }

        File file;
        try {
            file = File.createTempFile("openrefine-importer-test", xml ? ".xlsx" : ".xls");
            file.deleteOnExit();
            OutputStream outputStream = new FileOutputStream(file);
            wb.write(outputStream);
            outputStream.flush();
            outputStream.close();
            wb.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return file;
    }

    private static File createSheetsWithDifferentColumns(boolean xml) {

        final Workbook wb = xml ? new XSSFWorkbook() : new HSSFWorkbook();
        DataFormat dataFormat = wb.createDataFormat();

        CellStyle dateTimeStyle = wb.createCellStyle();
        dateTimeStyle.setDataFormat(dataFormat.getFormat(DATE_TIME_FORMAT));

        CellStyle dateStyle = wb.createCellStyle();
        dateStyle.setDataFormat(dataFormat.getFormat(DATE_FORMAT));

        CellStyle intStyle = wb.createCellStyle();
        intStyle.setDataFormat(dataFormat.getFormat(INTEGER_FORMAT));

        CellStyle floatStyle = wb.createCellStyle();
        floatStyle.setDataFormat(dataFormat.getFormat(FLOAT_FORMAT));

        CellStyle zeroStyle = wb.createCellStyle();
        zeroStyle.setDataFormat(dataFormat.getFormat(LEADING_ZERO_FORMAT));

        CellStyle otherStyle = wb.createCellStyle();
        otherStyle.setDataFormat(dataFormat.getFormat(OTHER_FORMAT));

        CellStyle currencyStyle = wb.createCellStyle();
        currencyStyle.setDataFormat(dataFormat.getFormat(CURRENCY_FORMAT));

        for (int s = 0; s < SHEETS; s++) {
            Sheet sheet = wb.createSheet("Test Sheet " + s);
            for (int row = 0; row < ROWS; row++) {
                createDataRow(sheet, row, NOW, dateTimeStyle, dateStyle, intStyle, floatStyle, zeroStyle, otherStyle, currencyStyle, s);
            }
        }

        File file;
        try {
            file = File.createTempFile("openrefine-importer-test", xml ? ".xlsx" : ".xls");
            file.deleteOnExit();
            OutputStream outputStream = new FileOutputStream(file);
            wb.write(outputStream);
            outputStream.flush();
            outputStream.close();
            wb.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return file;
    }

    private static void createDataRow(Sheet sheet, int row, LocalDateTime date, CellStyle dateTimeStyle, CellStyle dateStyle,
            CellStyle intStyle,
            CellStyle floatStyle, CellStyle zeroStyle, CellStyle otherStyle, CellStyle currencyStyle, int extra_columns) {
        int col = 0;
        Row r = sheet.createRow(row);
        Cell c;

        c = r.createCell(col++);
        c.setCellValue(row * 1.1); // double

        c = r.createCell(col++);
        c.setCellValue(row % 2 == 0); // boolean

        col++; // Placeholder for old Calendar test, so we don't have to redo column numbers. Available for reuse

        c = r.createCell(col++);
        c.setCellValue(date); // LocalDateTime
        c.setCellStyle(dateTimeStyle);

        c = r.createCell(col++);
        c.setCellValue(" Row " + row + " Col " + col); // string

        c = r.createCell(col++);
        c.setCellValue(""); // string

        c = r.createCell(col++);
        c.setCellValue(row); // integer

        c = r.createCell(col++);
        c.setCellValue(row * 1.1);
        c.setCellStyle(intStyle); // integer, despite value, due to formatting

        c = r.createCell(col++);
        c.setCellValue(row);
        c.setCellStyle(floatStyle); // float, despite value, due to formatting

        c = r.createCell(col++);
        c.setCellValue(row);
        c.setCellStyle(zeroStyle); // should import as string due to leading zeros

        c = r.createCell(col++);
        c.setCellValue(6172351322L);
        c.setCellStyle(otherStyle); // phone number format should import as string

        c = r.createCell(col++);
        c.setCellValue(date); // date
        c.setCellStyle(dateStyle); // dates alone should import as strings

        c = r.createCell(col++);
        c.setCellValue(1234.56);
        c.setCellStyle(currencyStyle); // currency should import as float

//    HSSFHyperlink hl = new HSSFHyperlink(HSSFHyperlink.LINK_URL);
//    hl.setLabel(cellData.text);
//    hl.setAddress(cellData.link);

        // Create extra columns to ensure sheet(i+1) has more columns than sheet(i)
        for (int i = 0; i < extra_columns; i++) {
            c = r.createCell(col++);
            c.setCellValue(i + extra_columns);
        }
    }

    // --helpers--
    private List<ObjectNode> prepareFileRecords(final File FILE, String filename) throws IOException {
        // File is assumed to be in job.getRawDataDir(), so copy it there
        FileUtils.copyFile(FILE, new File(job.getRawDataDir(), filename));
        List<ObjectNode> fileRecords = new ArrayList<>();
        fileRecords.add(ParsingUtilities.evaluateJsonStringToObjectNode(
                String.format("{\"fileName\": \"%s\", \"location\": \"%s\"}", filename, filename)));
        return fileRecords;
    }
}
