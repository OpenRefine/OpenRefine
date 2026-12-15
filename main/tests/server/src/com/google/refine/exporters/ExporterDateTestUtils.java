/*

Copyright 2026, OpenRefine Contributors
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

package com.google.refine.exporters;

import java.text.DateFormat;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import org.testng.annotations.DataProvider;

import com.google.refine.model.Cell;
import com.google.refine.model.Column;
import com.google.refine.model.ModelException;
import com.google.refine.model.Project;
import com.google.refine.model.Row;

/**
 * Shared fixtures for testing date formatting in the exporter tests.
 */
public class ExporterDateTestUtils {

    public static final OffsetDateTime TEST_DATE = OffsetDateTime.of(2023, 3, 15, 13, 45, 30, 0, ZoneOffset.UTC);

    /** Per-column options with a different date format for each of three columns. */
    public static final String PER_COLUMN_OPTIONS = "{\"columns\":["
            + "{\"name\":\"column0\",\"dateSettings\":{\"format\":\"iso-8601\",\"omitTime\":true}},"
            + "{\"name\":\"column1\",\"dateSettings\":{\"format\":\"locale-long\",\"omitTime\":false}},"
            + "{\"name\":\"column2\",\"dateSettings\":{\"format\":\"custom\",\"custom\":\"dd/MM/yyyy\"}}]}";

    /** Arguments are: format name, omitTime, java.text.DateFormat style (-1 for ISO-8601). */
    @DataProvider(name = "dateFormats")
    public static Object[][] dateFormats() {
        return new Object[][] {
                { "iso-8601", false, -1 }, { "iso-8601", true, -1 },
                { "locale-short", false, DateFormat.SHORT }, { "locale-short", true, DateFormat.SHORT },
                { "locale-medium", false, DateFormat.MEDIUM }, { "locale-medium", true, DateFormat.MEDIUM },
                { "locale-long", false, DateFormat.LONG }, { "locale-long", true, DateFormat.LONG },
        };
    }

    public static String expectedDate(int style, boolean omitTime, Locale locale) {
        if (style < 0) {
            return omitTime ? "2023-03-15" : "2023-03-15T13:45:30Z";
        }
        DateFormat df = omitTime ? DateFormat.getDateInstance(style, locale) : DateFormat.getDateTimeInstance(style, style, locale);
        df.setTimeZone(TimeZone.getTimeZone("UTC"));
        return df.format(Date.from(TEST_DATE.toInstant()));
    }

    public static String dateOptions(String format, boolean omitTime) {
        return "{\"columns\":[{\"name\":\"column0\",\"dateSettings\":{\"format\":\"" + format + "\",\"omitTime\":" + omitTime + "}}]}";
    }

    /** Adds columns column0..column(n-1) and a single row with {@link #TEST_DATE} in each. */
    public static void createDateGrid(Project project, int columns) {
        try {
            for (int i = 0; i < columns; i++) {
                project.columnModel.addColumn(i, new Column(i, "column" + i), true);
            }
        } catch (ModelException e) {
            throw new IllegalStateException("Could not create column", e);
        }
        Row row = new Row(columns);
        for (int i = 0; i < columns; i++) {
            row.cells.add(new Cell(TEST_DATE, null));
        }
        project.rows.add(row);
    }
}
