/*
 * Copyright 2022-2026 Quandary Peak Research, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.quandarypeak.simian;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests for {@link BlockMarkers} marker matching (issue #29): markers must be recognized
 * regardless of whitespace after the comment delimiter, across every comment style the
 * tokenizer supports, while still requiring a word boundary so the marker isn't mistaken for
 * a prefix of a longer, unrelated word.
 */
public class BlockMarkersTest {

    // -------------------------------------------------------------------------
    // Unit-level: BlockMarkers.isStart/isEnd directly
    // -------------------------------------------------------------------------

    private static final BlockMarkers MARKERS = new BlockMarkers("simian-off", "simian-on");

    @Test
    public void noLeadingWhitespaceStillMatches() {
        assertTrue(MARKERS.isStart("simian-off"));
    }

    @Test
    public void singleLeadingSpaceNowMatches() {
        assertTrue(MARKERS.isStart(" simian-off"));
    }

    @Test
    public void tabAndMultipleLeadingSpacesAlsoMatch() {
        assertTrue(MARKERS.isStart("\tsimian-off"));
        assertTrue(MARKERS.isStart("   simian-off"));
    }

    @Test
    public void caseInsensitivityHoldsTogetherWithLeadingWhitespace() {
        assertTrue(MARKERS.isStart("  Simian-Off"));
    }

    @Test
    public void nonMatchingCommentWithLeadingWhitespaceReturnsFalse() {
        assertFalse(MARKERS.isStart("  not a marker"));
    }

    @Test
    public void exactMarkerWithNothingFollowingMatches() {
        assertTrue(MARKERS.isStart("simian-off"));
        assertTrue(MARKERS.isEnd("simian-on"));
    }

    @Test
    public void markerFollowedByWordBoundaryMatches() {
        assertTrue(MARKERS.isStart("simian-off: see docs"));
        assertTrue(MARKERS.isStart("simian-off "));
        assertTrue(MARKERS.isStart("simian-off."));
    }

    @Test
    public void markerAsPrefixOfLongerWordDoesNotMatch() {
        assertFalse(MARKERS.isStart("simian-offline"));
        assertFalse(MARKERS.isStart("simian-off-by-design"));
    }

    // -------------------------------------------------------------------------
    // End-to-end: Checker/StreamLoader, mirroring the issue's exact Java repro shape
    // -------------------------------------------------------------------------

    static class CapturingAuditListener implements AuditListener {
        final List<String> blocks = new ArrayList<>();
        @Override public void startCheck(final Options options) {}
        @Override public void fileProcessed(final SourceFile sourceFile) {}
        @Override public void startSet(final int lineCount, final String fingerprint) {}
        @Override public void block(final Block block) {
            blocks.add(block.getSourceFile().getFilename() + ":" + block.getStartLineNumber() + "-" + block.getEndLineNumber());
        }
        @Override public void endSet(final String text) {}
        @Override public void endCheck(final CheckSummary summary) {}
        @Override public void error(final File file, final Throwable e) {}
    }

    private static final String BODY =
            "    int alpha = compute(1, \"one\") + offset(1);\n" +
            "    int beta = compute(2, \"two\") + offset(2);\n" +
            "    int gamma = compute(3, \"three\") + offset(3);\n" +
            "    int delta = compute(4, \"four\") + offset(4);\n" +
            "    int epsilon = compute(5, \"five\") + offset(5);\n" +
            "    int zeta = compute(6, \"six\") + offset(6);\n" +
            "    int eta = compute(7, \"seven\") + offset(7);\n";

    private static int duplicateBlockCount(final String startMarkerLine, final String endMarkerLine) throws IOException {
        final Options options = new Options();
        options.clear();
        options.setThreshold(6);
        options.setOption(Option.LANGUAGE, Language.JAVA);
        options.setOption(Option.IGNORE_BLOCKS, new BlockMarkers("simian-off", "simian-on"));

        final CapturingAuditListener listener = new CapturingAuditListener();
        final Checker checker = new Checker(listener, options);
        final StreamLoader streamLoader = new StreamLoader(checker);

        streamLoader.load("A.java", new StringReader(
                "public class A {\n" + startMarkerLine + "\n" + BODY + endMarkerLine + "\n}\n"));
        streamLoader.load("B.java", new StringReader(
                "public class B {\n" + startMarkerLine + "\n" + BODY + endMarkerLine + "\n}\n"));

        checker.check();
        return listener.blocks.size();
    }

    @Test
    public void lineCommentNoSpaceIsIgnored() throws IOException {
        assertEquals(0, duplicateBlockCount("    //simian-off", "    //simian-on"));
    }

    @Test
    public void lineCommentWithSpaceIsIgnored() throws IOException {
        // The exact issue #29 repro.
        assertEquals(0, duplicateBlockCount("    // simian-off", "    // simian-on"));
    }

    @Test
    public void blockCommentWithSpacingIsIgnored() throws IOException {
        assertEquals(0, duplicateBlockCount("    /* simian-off */", "    /* simian-on */"));
    }

    @Test
    public void blockCommentNoSpacingIsIgnored() throws IOException {
        assertEquals(0, duplicateBlockCount("    /*simian-off*/", "    /*simian-on*/"));
    }
}
