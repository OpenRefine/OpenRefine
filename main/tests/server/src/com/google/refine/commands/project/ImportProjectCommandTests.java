
package com.google.refine.commands.project;

import static org.mockito.ArgumentMatchers.matches;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;

import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import com.google.refine.ProjectManager;
import com.google.refine.ProjectMetadata;
import com.google.refine.commands.Command;
import com.google.refine.commands.CommandTestBase;
import com.google.refine.model.Project;

public class ImportProjectCommandTests extends CommandTestBase {

    @BeforeMethod
    public void setUpCommand() {
        command = new ImportProjectCommand();
    }

    @Test
    public void testImportWithNonFileProjectManager() throws Exception {
        when(request.getParameterMap()).thenReturn(Map.of("csrf_token", new String[] { Command.csrfFactory.getFreshToken() }));
        when(request.getContextPath()).thenReturn("");
        command = new ImportProjectCommand() {

            @Override
            protected void internalImport(HttpServletRequest request, Map<String, String> options, long projectID) {
                ProjectManager.singleton.registerProject(new Project(projectID) {
                }, new ProjectMetadata());
            }
        };

        command.doPost(request, response);

        verify(response).sendRedirect(matches("/project[?]project=[0-9]+"));
    }

    @Test
    public void testCSRFProtection() throws ServletException, IOException {
        command.doPost(request, response);
        assertCSRFCheckFailed();
    }
}
