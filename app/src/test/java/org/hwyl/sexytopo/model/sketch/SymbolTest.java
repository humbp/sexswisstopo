package org.hwyl.sexytopo.model.sketch;

import org.junit.Assert;
import org.junit.Test;

public class SymbolTest {

    @Test
    public void testTextIsNotOfferedAmongTheSymbols() {
        Assert.assertFalse(Symbol.pickable().contains(Symbol.TEXT));
        Assert.assertEquals(Symbol.values().length - 1, Symbol.pickable().size());
    }

    @Test
    public void testOldDrawingsWithTextSymbolFallBackToTheDefault() {
        Assert.assertEquals(Symbol.STALACTITE, Symbol.fromString("TEXT"));
        Assert.assertEquals(Symbol.STALACTITE, Symbol.fromString(null));
    }
}
