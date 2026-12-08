package dev.retrofold.launcher;

import org.junit.Test;
import static org.junit.Assert.*;

public class ModePolicyTest {
    @Test public void switchesFromCoverToInnerAtCalibratedBoundary() {
        assertFalse(ModePolicy.isExpanded("auto",420,600));
        assertFalse(ModePolicy.isExpanded("auto",599,600));
        assertTrue(ModePolicy.isExpanded("auto",600,600));
        assertTrue(ModePolicy.isExpanded("auto",720,600));
        assertFalse(ModePolicy.isExpanded("auto",720,740));
    }
    @Test public void manualPreviewOverridesDisplay() {
        assertTrue(ModePolicy.isExpanded("inner",420,600));
        assertFalse(ModePolicy.isExpanded("outer",720,600));
    }
    @Test public void favoritesAndUnfoldedLaunchesBypassCoverPause() {
        assertTrue(ModePolicy.needsPause(false,true,false));
        assertFalse(ModePolicy.needsPause(false,true,true));
        assertFalse(ModePolicy.needsPause(true,true,false));
        assertFalse(ModePolicy.needsPause(false,false,false));
    }
}
