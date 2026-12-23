/*

Copyright 2026, OpenRefine contributors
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

package com.google.refine.expr.functions.math;

import org.testng.Assert;
import org.testng.annotations.Test;

import com.google.refine.expr.EvalError;
import com.google.refine.expr.ParsingException;
import com.google.refine.grel.GrelTestBase;

public class FactNTest extends GrelTestBase {

    @Test
    public void testBaseAndRegularCases() {
        Assert.assertEquals(invoke("factn", 0, 1), 1L);
        Assert.assertEquals(invoke("factn", 1, 1), 1L);
        Assert.assertEquals(invoke("factn", 0, 3), 1L);
        Assert.assertEquals(invoke("factn", 1, 3), 1L);
        Assert.assertEquals(invoke("factn", 4, 1), 24L);
        Assert.assertEquals(invoke("factn", 10, 3), 280L);
        Assert.assertEquals(invoke("factn", 20, 1), 2432902008176640000L);
    }

    @Test
    public void testSequenceThatStepsPastOne() {
        Assert.assertEquals(invoke("factn", 8, 3), 80L);
        Assert.assertEquals(invoke("factn", 11, 3), 880L);
        Assert.assertEquals(invoke("factn", 6, 4), 12L);
    }

    @Test
    public void testNegativeValue() {
        Assert.assertThrows(IllegalArgumentException.class, () -> invoke("factn", -1, 1));
    }

    @Test
    public void testOverflowIsReported() {
        ArithmeticException factnOverflow = Assert.expectThrows(ArithmeticException.class, () -> invoke("factn", 45, 3));
        Assert.assertEquals(factnOverflow.getMessage(), "Integer overflow computing factorial");

        ArithmeticException factOverflow = Assert.expectThrows(ArithmeticException.class, () -> invoke("factn", 21, 1));
        Assert.assertEquals(factOverflow.getMessage(), "Integer overflow computing factorial");
    }

    @Test
    public void testZeroOrNegativeStep() {
        Assert.assertThrows(IllegalArgumentException.class, () -> invoke("factn", 5, 0));
        Assert.assertThrows(IllegalArgumentException.class, () -> invoke("factn", 5, -2));
        Assert.assertThrows(IllegalArgumentException.class, () -> invoke("factn", 0, 0));
        Assert.assertThrows(IllegalArgumentException.class, () -> invoke("factn", 1, -1));
    }

    @Test
    public void testGrelEvaluationErrors() throws ParsingException {
        parseEvalType(bindings, "factn(5, 0)", EvalError.class);
        parseEvalType(bindings, "factn(45, 3)", EvalError.class);
        parseEval(bindings, new String[] { "factn(8, 3)", "80" });
    }
}
