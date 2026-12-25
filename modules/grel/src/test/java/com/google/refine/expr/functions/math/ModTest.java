
package com.google.refine.expr.functions.math;

import org.testng.Assert;
import org.testng.annotations.Test;

import com.google.refine.grel.GrelTestBase;

public class ModTest extends GrelTestBase {

    @Test
    public void testDocumentedExample() {
        Assert.assertEquals(((Number) invoke("mod", 74, 9)).longValue(), 2L);
    }

    @Test
    public void testLongOperands() {
        // 10000000000 % 7 = 4; 10000000000 does not fit in an int
        Assert.assertEquals(((Number) invoke("mod", 10000000000L, 7)).longValue(), 10000000000L % 7);
    }
}
