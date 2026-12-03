
package com.google.refine.commands;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletResponse;

import com.fasterxml.jackson.databind.JsonNode;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import com.google.refine.ProjectManager;
import com.google.refine.io.FileProjectManager;
import com.google.refine.util.ParsingUtilities;

public class GetWorkspaceSpaceCommandTests extends CommandTestBase {

    @BeforeMethod
    public void setUpCommand() {
        command = new GetWorkspaceSpaceCommand();
    }

    @Test
    public void reportsOnlyTheConfiguredWorkspaceCapacity() throws ServletException, IOException {
        useWorkspace(workspaceDir);

        command.doGet(request, response);
        JsonNode result = ParsingUtilities.mapper.readTree(writer.toString());

        assertEquals(result.size(), 2);
        long total = result.path("totalBytes").asLong(-1);
        long available = result.path("availableBytes").asLong(-1);
        assertEquals(total, Files.getFileStore(workspaceDir.toPath()).getTotalSpace());
        assertTrue(available >= 0 && available <= total);
    }

    @Test
    public void handlesTheWorkspaceFileStoreBeingUnavailable() throws ServletException, IOException {
        useWorkspace(new File(workspaceDir, "nonexistent-directory"));

        command.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        assertEquals(ParsingUtilities.mapper.readTree(writer.toString()).path("code").asText(), "unavailable");
    }

    private void useWorkspace(File dir) {
        FileProjectManager manager = mock(FileProjectManager.class);
        when(manager.getWorkspaceDir()).thenReturn(dir);
        ProjectManager.singleton = manager;
    }
}
