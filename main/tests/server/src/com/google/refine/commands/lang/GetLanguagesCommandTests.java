
package com.google.refine.commands.lang;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.Collator;
import java.util.Collections;

import javax.servlet.ServletException;

import com.fasterxml.jackson.databind.JsonNode;
import edu.mit.simile.butterfly.ButterflyModule;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import com.google.refine.RefineServlet;
import com.google.refine.commands.CommandTestBase;
import com.google.refine.util.ParsingUtilities;
import com.google.refine.util.TestUtils;

public class GetLanguagesCommandTests extends CommandTestBase {

    private File moduleDirectory;

    @BeforeMethod
    public void setUpCommand() throws IOException {
        moduleDirectory = TestUtils.createTempDirectory("openrefine-test-languages");
        File langsDirectory = new File(moduleDirectory, "langs");
        assertTrue(langsDirectory.mkdir());

        writeLanguage(langsDirectory, "aa", "Alpha");
        writeLanguage(langsDirectory, "bb", "Alpha");
        writeLanguage(langsDirectory, "fr", "Fran\u00e7ais");
        writeLanguage(langsDirectory, "ru", "\u0420\u0443\u0441\u0441\u043a\u0438\u0439");
        writeLanguage(langsDirectory, "zh", "\u7b80\u4f53\u4e2d\u6587");

        ButterflyModule coreModule = mock(ButterflyModule.class);
        when(coreModule.getPath()).thenReturn(moduleDirectory);
        RefineServlet servlet = mock(RefineServlet.class);
        when(servlet.getModule("core")).thenReturn(coreModule);

        command = new GetLanguagesCommand();
        command.init(servlet);
    }

    @Test
    public void testLanguagesAreSortedWithCodeTieBreaker() throws ServletException, IOException {
        when(request.getParameter("module")).thenReturn("core");

        command.doGet(request, response);

        JsonNode languages = ParsingUtilities.mapper.readTree(writer.toString()).get("languages");
        Collator collator = Collator.getInstance();

        for (int i = 1; i < languages.size(); i++) {
            JsonNode previous = languages.get(i - 1);
            JsonNode current = languages.get(i);
            int labelComparison = collator.compare(
                    previous.get("label").asText(),
                    current.get("label").asText());
            assertTrue(labelComparison <= 0);

            if (labelComparison == 0) {
                assertTrue(previous.get("code").asText()
                        .compareTo(current.get("code").asText()) <= 0);
            }
        }

        assertEquals(findLanguage(languages, "en").get("label").asText(), "English");
        assertEquals(findLanguage(languages, "aa").get("label").asText(), "Alpha");
        assertEquals(findLanguage(languages, "bb").get("label").asText(), "Alpha");
        assertEquals(findLanguage(languages, "fr").get("label").asText(), "Fran\u00e7ais");
        assertEquals(findLanguage(languages, "ru").get("label").asText(), "\u0420\u0443\u0441\u0441\u043a\u0438\u0439");
        assertEquals(findLanguage(languages, "zh").get("label").asText(), "\u7b80\u4f53\u4e2d\u6587");
        assertTrue(indexOfCode(languages, "aa") < indexOfCode(languages, "bb"));
    }

    private void writeLanguage(File langsDirectory, String code, String label) throws IOException {
        String json = ParsingUtilities.mapper.writeValueAsString(
                Collections.singletonMap("name", label));
        Files.writeString(
                new File(langsDirectory, "translation-" + code + ".json").toPath(),
                json,
                StandardCharsets.UTF_8);
    }

    private JsonNode findLanguage(JsonNode languages, String code) {
        for (JsonNode language : languages) {
            if (code.equals(language.get("code").asText())) {
                return language;
            }
        }
        throw new AssertionError("Missing language code: " + code);
    }

    private int indexOfCode(JsonNode languages, String code) {
        for (int i = 0; i < languages.size(); i++) {
            if (code.equals(languages.get(i).get("code").asText())) {
                return i;
            }
        }
        throw new AssertionError("Missing language code: " + code);
    }
}
