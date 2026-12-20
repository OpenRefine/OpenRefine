
package com.google.refine.expr.functions.math;

import org.testng.Assert;
import org.testng.annotations.Test;

import com.google.refine.expr.EvalError;
import com.google.refine.grel.GrelTestBase;

public class ModTest extends GrelTestBase {

    @Test
    public void testSmallOperands() {
        Assert.assertEquals(((Number) invoke("mod", 17, 5)).longValue(), 2L);
        Assert.assertEquals(((Number) invoke("mod", -17, 5)).longValue(), -2L);
    }

    @Test
    public void testOperandsBeyondIntRange() {
        Assert.assertEquals(((Number) invoke("mod", 10000000000L, 7)).longValue(), 10000000000L % 7);
        Assert.assertEquals(((Number) invoke("mod", 7, 10000000000L)).longValue(), 7L);
    }

    @Test
    public void testInvalidParams() {
        Assert.assertTrue(invoke("mod", 1) instanceof EvalError);
        Assert.assertTrue(invoke("mod", "a", 1) instanceof EvalError);
    }
}
