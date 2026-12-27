/*******************************************************************************
 * Copyright (C) 2026, OpenRefine contributors
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice,
 *    this list of conditions and the following disclaimer.
 *
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 ******************************************************************************/

package com.google.refine.operations.recon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.refine.model.Recon;
import com.google.refine.model.Recon.Judgment;
import com.google.refine.model.ReconCandidate;

/**
 * Accumulates a shared {@link Recon} object marked as a new topic across multiple cells, preserving and deduplicating
 * reconciliation candidates from the affected cells.
 */
class SharedNewReconBuilder {

    private static final Comparator<ReconCandidate> SCORE_DESCENDING = (a, b) -> Double.compare(b.score, a.score);

    private final Recon recon;
    private final boolean adoptServiceMetadata;
    private boolean serviceMetadataAdopted = false;
    private final Set<Recon> seenSourceRecons = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<String, ReconCandidate> candidatesById = new LinkedHashMap<>();
    private final List<ReconCandidate> candidatesWithoutId = new ArrayList<>();

    SharedNewReconBuilder(Recon recon, String judgmentAction, boolean adoptServiceMetadata) {
        this.recon = recon;
        this.adoptServiceMetadata = adoptServiceMetadata;
        this.recon.judgment = Judgment.New;
        this.recon.judgmentBatchSize = 0;
        this.recon.judgmentAction = judgmentAction;
    }

    Recon addCellRecon(Recon source) {
        recon.judgmentBatchSize++;
        if (source == null || !seenSourceRecons.add(source)) {
            return recon;
        }
        boolean hasServiceMetadata = (source.service != null && !"unknown".equals(source.service))
                || source.identifierSpace != null
                || source.schemaSpace != null;
        if (adoptServiceMetadata && !serviceMetadataAdopted && hasServiceMetadata) {
            recon.service = source.service;
            recon.identifierSpace = source.identifierSpace;
            recon.schemaSpace = source.schemaSpace;
            serviceMetadataAdopted = true;
        }
        if (source.candidates != null) {
            for (ReconCandidate candidate : source.candidates) {
                addCandidate(candidate);
            }
        }
        return recon;
    }

    private void addCandidate(ReconCandidate candidate) {
        if (candidate == null) {
            return;
        }
        if (candidate.id == null) {
            if (!candidatesWithoutId.contains(candidate)) {
                candidatesWithoutId.add(candidate);
            }
            return;
        }
        ReconCandidate existing = candidatesById.get(candidate.id);
        if (existing == null
                || (Double.isNaN(existing.score) && !Double.isNaN(candidate.score))
                || candidate.score > existing.score) {
            candidatesById.put(candidate.id, candidate);
        }
    }

    void finish() {
        if (candidatesById.isEmpty() && candidatesWithoutId.isEmpty()) {
            return;
        }
        List<ReconCandidate> merged = new ArrayList<>(candidatesById.size() + candidatesWithoutId.size());
        merged.addAll(candidatesById.values());
        merged.addAll(candidatesWithoutId);
        merged.sort(SCORE_DESCENDING);
        recon.candidates = merged;
        recon.error = null;
    }
}
