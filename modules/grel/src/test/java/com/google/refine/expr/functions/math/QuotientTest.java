
package com.google.refine.expr.functions.math;

import org.testng.Assert;
import org.testng.annotations.Test;

import com.google.refine.grel.GrelTestBase;

public class QuotientTest extends GrelTestBase {

    @Test
    public void testRoundsDownTowardsNegativeInfinity() {
        Assert.assertEquals(invoke("quotient", 9, 2), 4.0);
        Assert.assertEquals(invoke("quotient", -9, 2), -5.0);
        Assert.assertEquals(invoke("quotient", 9, -2), -5.0);
        Assert.assertEquals(invoke("quotient", -9, -2), 4.0);
    }
}
