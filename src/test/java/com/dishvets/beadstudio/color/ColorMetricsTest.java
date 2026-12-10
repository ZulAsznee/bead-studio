package com.dishvets.beadstudio.color;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ColorMetricsTest {

    @Test
    void whiteAndBlackConvertAccuratelyToLab() {
        LabColor white = LabColor.fromHex("#FFFFFF");
        assertEquals(100.0, white.l(), 0.05);
        assertEquals(0.0, white.a(), 0.05);
        assertEquals(0.0, white.b(), 0.05);

        LabColor black = LabColor.fromHex("#000000");
        assertEquals(0.0, black.l(), 0.05);
        assertEquals(0.0, black.a(), 0.05);
        assertEquals(0.0, black.b(), 0.05);
    }

    @Test
    void ciede2000MatchesSharmaReferencePair() {
        // Sharma, Wu, Dalal (2005) Pair #1: (50.0, 2.6772, -79.7751) vs (50.0, 0.0, -82.7485) -> 2.0425
        LabColor c1 = new LabColor(50.0, 2.6772, -79.7751);
        LabColor c2 = new LabColor(50.0, 0.0, -82.7485);
        double de = ColorMetrics.ciede2000(c1, c2);
        assertEquals(2.0425, de, 0.001);
        assertEquals(de, ColorMetrics.ciede2000(c2, c1), 1e-9);
        assertEquals(0.0, ColorMetrics.ciede2000(c1, c1), 1e-9);
    }

    @Test
    void contrastHelperDistinguishesLightAndDarkSwatches() {
        assertTrue(LabColor.isTextDark("#FACC15"));
        assertTrue(LabColor.isTextDark("#F8FAFC"));
        assertFalse(LabColor.isTextDark("#1E293B"));
        assertFalse(LabColor.isTextDark("#881337"));
    }
}
