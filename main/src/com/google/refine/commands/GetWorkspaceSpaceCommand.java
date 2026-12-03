
package com.google.refine.commands;

import java.io.IOException;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.refine.ProjectManager;
import com.google.refine.io.FileProjectManager;

public class GetWorkspaceSpaceCommand extends Command {

    @Override
    public void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Map<String, Long> space = Map.of();
        if (ProjectManager.singleton instanceof FileProjectManager) {
            FileProjectManager manager = (FileProjectManager) ProjectManager.singleton;
            try {
                FileStore store = Files.getFileStore(manager.getWorkspaceDir().toPath());
                long available = store.getUsableSpace();
                long total = store.getTotalSpace();
                if (total > 0 && available >= 0 && available <= total) {
                    space = Map.of("availableBytes", available, "totalBytes", total);
                }
            } catch (IOException | SecurityException e) {
                // The workspace's file store may be temporarily unavailable.
            }
        }

        if (space.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            respondJSON(response, Map.of("code", "unavailable"));
        } else {
            respondJSON(response, space);
        }
    }
}
