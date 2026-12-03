
package com.google.refine.commands;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletResponse;

import com.fasterxml.jackson.databind.JsonNode;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import com.google.refine.ProjectManager;
import com.google.refine.io.FileProjectManager;
import com.google.refine.util.ParsingUtilities;

public class GetWorkspaceSpaceCommandTests extends CommandTestBase {

    private Path workspace;

    @BeforeMethod
    public void setUpCommand() throws IOException {
        command = new GetWorkspaceSpaceCommand();
        workspace = Files.createTempDirectory("openrefine-space-test");
    }

    @AfterMethod
    public void deleteWorkspace() throws IOException {
        if (workspace != null) {
            Files.deleteIfExists(workspace);
        }
    }

    @Test
    public void reportsOnlyTheConfiguredWorkspaceCapacity() throws ServletException, IOException {
        useWorkspace(workspace.toFile());

        command.doGet(request, response);
        JsonNode result = ParsingUtilities.mapper.readTree(writer.toString());

        assertEquals(result.size(), 2);
        long total = result.path("totalBytes").asLong(-1);
        long available = result.path("availableBytes").asLong(-1);
        assertEquals(total, Files.getFileStore(workspace).getTotalSpace());
        assertTrue(available >= 0 && available <= total);
    }

    @Test
    public void handlesTheWorkspaceFileStoreBeingUnavailable() throws ServletException, IOException {
        useWorkspace(workspace.resolve("nonexistent-directory").toFile());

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
