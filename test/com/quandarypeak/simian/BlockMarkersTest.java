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

    @Test
    public void emptyAndWhitespaceOnlyTextDoesNotMatchAndDoesNotCrash() {
        assertFalse(MARKERS.isStart(""));
        assertFalse(MARKERS.isStart("   "));
        assertFalse(MARKERS.isStart("\t\t"));
    }

    @Test
    public void explanatoryCommentMidSentenceDoesNotFalseTrigger() {
        // Mentions the marker mid-sentence - documented as safe in README.md.
        assertFalse(MARKERS.isStart("Note: this file uses simian-off / simian-on markers"));
    }

    @Test
    public void explanatoryCommentStartingWithMarkerTextDoesFalseTrigger() {
        // Documented limitation in README.md: indistinguishable from a real directive, since
        // matching is prefix-based rather than semantic.
        assertTrue(MARKERS.isStart("simian-off: see docs for why this exists"));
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

    // -------------------------------------------------------------------------
    // Placement and robustness corner cases
    // -------------------------------------------------------------------------

    @Test
    public void midLineBlockCommentMarkerIsRecognized() throws IOException {
        // The marker doesn't have to be alone on its own line.
        final String fileA = "class A {\n" +
                "    int before = 1; /* simian-off */ int alpha = compute(1) + offset(1);\n" +
                "    int beta = compute(2) + offset(2);\n" +
                "    int gamma = compute(3) + offset(3);\n" +
                "    int delta = compute(4) + offset(4);\n" +
                "    int epsilon = compute(5) + offset(5); /* simian-on */ int after = 2;\n" +
                "}\n";
        final String fileB = fileA.replace("class A", "class B");

        final Options options = new Options();
        options.clear();
        options.setThreshold(5);
        options.setOption(Option.LANGUAGE, Language.JAVA);
        options.setOption(Option.IGNORE_BLOCKS, new BlockMarkers("simian-off", "simian-on"));
        final CapturingAuditListener listener = new CapturingAuditListener();
        final Checker checker = new Checker(listener, options);
        final StreamLoader streamLoader = new StreamLoader(checker);
        streamLoader.load("A.java", new StringReader(fileA));
        streamLoader.load("B.java", new StringReader(fileB));
        checker.check();

        assertEquals(0, listener.blocks.size());
    }

    @Test
    public void unterminatedBlockCommentDoesNotHangOrCrash() throws IOException {
        // No closing */ anywhere in the file - readBlockComment must hit EOF cleanly rather
        // than hanging or throwing.
        final Options options = new Options();
        options.clear();
        options.setOption(Option.LANGUAGE, Language.JAVA);
        final CapturingAuditListener listener = new CapturingAuditListener();
        final Checker checker = new Checker(listener, options);
        final StreamLoader streamLoader = new StreamLoader(checker);
        streamLoader.load("A.java", new StringReader("class A {\n/* simian-off\n int a = 1;\n"));
        checker.check(); // must return, not hang or throw
    }

    @Test
    public void nestedStartMarkersKeepBlockSuppressedUntilMatchingEndCount() throws IOException {
        // Two "start" markers before only one "end" - pre-existing count-based nesting in
        // BlockMarkerState (unaffected by this fix's text-matching change) means the block
        // stays suppressed past the single "end", through the lines that follow it too.
        final String fileA = "class A {\n" +
                "    // simian-off\n" +
                "    // simian-off\n" +
                "    int alpha = compute(1) + offset(1);\n" +
                "    int beta = compute(2) + offset(2);\n" +
                "    int gamma = compute(3) + offset(3);\n" +
                "    int delta = compute(4) + offset(4);\n" +
                "    int epsilon = compute(5) + offset(5);\n" +
                "    // simian-on\n" +
                "    int after1 = compute(6) + offset(6);\n" +
                "    int after2 = compute(7) + offset(7);\n" +
                "    int after3 = compute(8) + offset(8);\n" +
                "    int after4 = compute(9) + offset(9);\n" +
                "    int after5 = compute(10) + offset(10);\n" +
                "}\n";
        final String fileB = fileA.replace("class A", "class B");

        final Options options = new Options();
        options.clear();
        options.setThreshold(5);
        options.setOption(Option.LANGUAGE, Language.JAVA);
        options.setOption(Option.IGNORE_BLOCKS, new BlockMarkers("simian-off", "simian-on"));
        final CapturingAuditListener listener = new CapturingAuditListener();
        final Checker checker = new Checker(listener, options);
        final StreamLoader streamLoader = new StreamLoader(checker);
        streamLoader.load("A.java", new StringReader(fileA));
        streamLoader.load("B.java", new StringReader(fileB));
        checker.check();

        // Both the original body and the "after" lines remain suppressed (count=2 after two
        // starts, count=1 - still "in block" - after only one end), so no duplicates surface.
        assertEquals(0, listener.blocks.size());
    }

    // -------------------------------------------------------------------------
    // Markers shared with the built-in #region support (C#) and #Region support (VB) -
    // real, pre-existing features with no prior test coverage that route through the exact
    // same BlockMarkers/BlockMarkerState matching this fix changed.
    // -------------------------------------------------------------------------

    @Test
    public void csharpRegionMarkerStillWorksAfterWordBoundaryFix() throws IOException {
        final String body =
                "class X {\n" +
                "#region Stuff\n" +
                "    int a = compute(1) + offset(1);\n" +
                "    int b = compute(2) + offset(2);\n" +
                "    int c = compute(3) + offset(3);\n" +
                "    int d = compute(4) + offset(4);\n" +
                "    int e = compute(5) + offset(5);\n" +
                "#endregion\n" +
                "}\n";

        final Options options = new Options();
        options.clear();
        options.setThreshold(5);
        options.setOption(Option.LANGUAGE, Language.C_SHARP);
        options.setOption(Option.IGNORE_REGIONS, true);
        final CapturingAuditListener listener = new CapturingAuditListener();
        final Checker checker = new Checker(listener, options);
        final StreamLoader streamLoader = new StreamLoader(checker);
        streamLoader.load("A.cs", new StringReader(body));
        streamLoader.load("B.cs", new StringReader(body.replace("class X", "class Y")));
        checker.check();

        assertEquals("C# #region/#endregion must still suppress the block", 0, listener.blocks.size());
    }

    @Test
    public void vbRegionMarkerStillWorksAfterWordBoundaryFix() throws IOException {
        // VB's configured end marker is just "#End" (matching "#End Region", "#End If", etc.)
        // - exercises the word-boundary fix against a real marker that's itself a prefix of
        // more than one real directive, distinguished only by the word that follows it.
        final String body =
                "Class X\n" +
                "#Region \"Stuff\"\n" +
                "    Dim a As Integer = Compute(1) + Offset(1)\n" +
                "    Dim b As Integer = Compute(2) + Offset(2)\n" +
                "    Dim c As Integer = Compute(3) + Offset(3)\n" +
                "    Dim d As Integer = Compute(4) + Offset(4)\n" +
                "    Dim e As Integer = Compute(5) + Offset(5)\n" +
                "#End Region\n" +
                "End Class\n";

        final Options options = new Options();
        options.clear();
        options.setThreshold(5);
        options.setOption(Option.LANGUAGE, Language.VB);
        options.setOption(Option.IGNORE_REGIONS, true);
        final CapturingAuditListener listener = new CapturingAuditListener();
        final Checker checker = new Checker(listener, options);
        final StreamLoader streamLoader = new StreamLoader(checker);
        streamLoader.load("A.vb", new StringReader(body));
        streamLoader.load("B.vb", new StringReader(body.replace("Class X", "Class Y")));
        checker.check();

        assertEquals("VB #Region/#End Region must still suppress the block", 0, listener.blocks.size());
    }

    // -------------------------------------------------------------------------
    // Every other comment-delimiter style in the codebase, and every other entry point into
    // the shared tokenizer, exercising -ignoreBlocks (not the built-in #region feature) with a
    // marker in that language's real comment style. Confirmed by inspecting every
    // commentChar/slashSlashComments/slashStarComments/dashDashComments call in the codebase
    // that these four styles - //, /* */, #, -- - are the complete set.
    // -------------------------------------------------------------------------

    private static int duplicateBlockCount(final Language language, final String fileA, final String fileB) throws IOException {
        final Options options = new Options();
        options.clear();
        options.setThreshold(5);
        options.setOption(Option.LANGUAGE, language);
        options.setOption(Option.IGNORE_BLOCKS, new BlockMarkers("simian-off", "simian-on"));

        final CapturingAuditListener listener = new CapturingAuditListener();
        final Checker checker = new Checker(listener, options);
        final StreamLoader streamLoader = new StreamLoader(checker);
        streamLoader.load("A.ext", new StringReader(fileA));
        streamLoader.load("B.ext", new StringReader(fileB));
        checker.check();
        return listener.blocks.size();
    }

    @Test
    public void csharpBlockCommentMarkerIsRecognized() throws IOException {
        final String body = "class X {\n" +
                "/* simian-off */\n" +
                "    int a = compute(1) + offset(1);\n" +
                "    int b = compute(2) + offset(2);\n" +
                "    int c = compute(3) + offset(3);\n" +
                "    int d = compute(4) + offset(4);\n" +
                "    int e = compute(5) + offset(5);\n" +
                "/* simian-on */\n" +
                "}\n";
        assertEquals(0, duplicateBlockCount(Language.C_SHARP, body, body.replace("class X", "class Y")));
    }

    @Test
    public void goBlockCommentMarkerIsRecognized() throws IOException {
        final String body = "func X() {\n" +
                "/* simian-off */\n" +
                "    a := compute(1) + offset(1)\n" +
                "    b := compute(2) + offset(2)\n" +
                "    c := compute(3) + offset(3)\n" +
                "    d := compute(4) + offset(4)\n" +
                "    e := compute(5) + offset(5)\n" +
                "/* simian-on */\n" +
                "}\n";
        assertEquals(0, duplicateBlockCount(Language.GO, body, body.replace("func X", "func Y")));
    }

    @Test
    public void pythonHashCommentMarkerIsRecognized() throws IOException {
        final String body = "def x():\n" +
                "    # simian-off\n" +
                "    a = compute(1) + offset(1)\n" +
                "    b = compute(2) + offset(2)\n" +
                "    c = compute(3) + offset(3)\n" +
                "    d = compute(4) + offset(4)\n" +
                "    e = compute(5) + offset(5)\n" +
                "    # simian-on\n";
        assertEquals(0, duplicateBlockCount(Language.PYTHON, body, body.replace("def x", "def y")));
    }

    @Test
    public void rubyHashCommentMarkerIsRecognized() throws IOException {
        final String body = "def x\n" +
                "  # simian-off\n" +
                "  a = compute(1) + offset(1)\n" +
                "  b = compute(2) + offset(2)\n" +
                "  c = compute(3) + offset(3)\n" +
                "  d = compute(4) + offset(4)\n" +
                "  e = compute(5) + offset(5)\n" +
                "  # simian-on\n" +
                "end\n";
        assertEquals(0, duplicateBlockCount(Language.RUBY, body, body.replace("def x", "def y")));
    }

    @Test
    public void sqlDashDashCommentMarkerIsRecognized() throws IOException {
        // dashDashComments is only enabled for SQL in this codebase - the one language that
        // actually uses this fourth comment style. The distinguishing wrapper content
        // ("marker_a"/"marker_b") is kept outside the suppressed block, same as the
        // class-name/func-name wrappers in the other cross-language tests above, so the
        // marked block's content is identical between A and B and the test isn't vacuous.
        final String body = "select context_marker from dual;\n" +
                "-- simian-off\n" +
                "select a1, b1, c1, d1, e1\n" +
                "from shared_table\n" +
                "where a1 = compute(1) and b1 = offset(1)\n" +
                "and c1 = compute(2) and d1 = offset(2)\n" +
                "and e1 = compute(3)\n" +
                "-- simian-on\n";
        assertEquals(0, duplicateBlockCount(Language.SQL,
                body.replace("context_marker", "marker_a"),
                body.replace("context_marker", "marker_b")));
    }
}
