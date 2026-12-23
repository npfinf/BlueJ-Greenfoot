/*
 This file is part of the BlueJ program. 
 Copyright (C) 2026  Michael Kolling and John Rosenberg 

 This program is free software; you can redistribute it and/or 
 modify it under the terms of the GNU General Public License 
 as published by the Free Software Foundation; either version 2 
 of the License, or (at your option) any later version. 

 This program is distributed in the hope that it will be useful, 
 but WITHOUT ANY WARRANTY; without even the implied warranty of 
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the 
 GNU General Public License for more details. 

 You should have received a copy of the GNU General Public License 
 along with this program; if not, write to the Free Software 
 Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA. 

 This file is subject to the Classpath exception as provided in the  
 LICENSE.txt file that accompanied this code.
 */
package bluej.editor.flow;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import bluej.editor.base.TextLine.ConditionPart;
import bluej.editor.base.TextLine.StyledSegment;
import bluej.parser.lexer.JavaLexer;
import bluej.parser.lexer.JavaTokenTypes;
import bluej.parser.lexer.LocatableToken;
import threadchecker.OnThread;
import threadchecker.Tag;

/**
 * Finds the conditions of if, while, do-while and for statements in Java source code,
 * so that the editor can highlight them, and can point out where one is missing.
 *
 * This works on the tokens rather than on the parse tree, because the interesting case is
 * code which is still incomplete.
 */
class ConditionFinder
{
    /**
     * A part of a condition within one line.  Positions are relative to the start of the source.
     *
     * @param start Start position, inclusive.
     * @param end End position, exclusive.  If this equals start, the condition
     *            is missing and should be inserted at this position.
     */
    @OnThread(Tag.Any)
    static record Range(int start, int end)
    {
        boolean isMissing()
        {
            return start == end;
        }
    }

    /**
     * Finds all conditions in the given source.
     *
     * @return The ranges in order of their position, without any overlap.
     *         A condition which spans several lines has one range per line.
     */
    static List<Range> find(String source)
    {
        List<LocatableToken> tokens = tokenize(source);
        List<Range> ranges = new ArrayList<>();
        for (int i = 0; i + 1 < tokens.size(); i++)
        {
            int type = tokens.get(i).getType();
            boolean isFor = type == JavaTokenTypes.LITERAL_for;
            if ((isFor || type == JavaTokenTypes.LITERAL_if || type == JavaTokenTypes.LITERAL_while)
                && tokens.get(i + 1).getType() == JavaTokenTypes.LPAREN)
            {
                addCondition(source, tokens, i + 1, isFor, ranges);
            }
        }
        return ranges;
    }

    private static List<LocatableToken> tokenize(String source)
    {
        List<LocatableToken> tokens = new ArrayList<>();
        JavaLexer lexer = new JavaLexer(new StringReader(source));
        for (LocatableToken t = lexer.nextToken(); t.getType() != JavaTokenTypes.EOF; t = lexer.nextToken())
        {
            if (t.getType() != JavaTokenTypes.SL_COMMENT && t.getType() != JavaTokenTypes.ML_COMMENT)
            {
                tokens.add(t);
            }
        }
        return tokens;
    }

    /**
     * Adds the ranges for the condition in the brackets which open at the given token index.
     * Adds nothing if the closing bracket is missing, or if it is a for-each loop.
     */
    private static void addCondition(String source, List<LocatableToken> tokens, int open, boolean isFor, List<Range> ranges)
    {
        int parens = 0;
        int curlies = 0;
        // The token before the condition, and the one after it (-1 if not found yet):
        int before = isFor ? -1 : open;
        int after = -1;
        int close = -1;
        for (int i = open; i < tokens.size() && close == -1; i++)
        {
            switch (tokens.get(i).getType())
            {
                case JavaTokenTypes.LPAREN:
                    parens += 1;
                    break;
                case JavaTokenTypes.RPAREN:
                    parens -= 1;
                    if (parens == 0)
                    {
                        close = i;
                    }
                    break;
                case JavaTokenTypes.LCURLY:
                    if (parens == 1 && curlies == 0)
                    {
                        // This is the body already, so the closing bracket is missing:
                        return;
                    }
                    curlies += 1;
                    break;
                case JavaTokenTypes.RCURLY:
                    curlies -= 1;
                    if (curlies < 0)
                    {
                        return;
                    }
                    break;
                case JavaTokenTypes.SEMI:
                    if (curlies > 0)
                    {
                        // Within the body of a lambda expression
                        break;
                    }
                    if (!isFor || parens != 1 || after != -1)
                    {
                        return;
                    }
                    if (before == -1)
                    {
                        before = i;
                    }
                    else
                    {
                        after = i;
                    }
                    break;
            }
        }
        if (!isFor)
        {
            after = close;
        }
        if (close == -1 || after == -1)
        {
            return;
        }
        if (after == before + 1)
        {
            addRange(ranges, tokens.get(before).getEndPosition(), tokens.get(before).getEndPosition());
            return;
        }

        int start = tokens.get(before + 1).getPosition();
        int end = start;
        for (int i = before + 1; i < after; i++)
        {
            int tokenStart = tokens.get(i).getPosition();
            if (source.substring(end, tokenStart).indexOf('\n') != -1)
            {
                addRange(ranges, start, end);
                start = tokenStart;
            }
            end = tokens.get(i).getEndPosition();
            // Text blocks span several lines:
            for (int newline = source.indexOf('\n', tokenStart); newline != -1 && newline < end; newline = source.indexOf('\n', newline + 1))
            {
                addRange(ranges, start, newline);
                start = newline + 1;
            }
        }
        addRange(ranges, start, end);
    }

    private static void addRange(List<Range> ranges, int start, int end)
    {
        // Conditions inside a condition (in the body of a lambda expression) are already covered:
        if (ranges.isEmpty() || start >= ranges.get(ranges.size() - 1).end())
        {
            ranges.add(new Range(start, end));
        }
    }

    /**
     * Marks the conditions in the segments of one line.  The text stays the same: a missing
     * condition is marked by an additional segment with an empty text.
     *
     * @param segments The segments which make up the line
     * @param lineStart The position of the start of the line within the source
     * @param ranges The conditions of the whole source, as given by find()
     */
    @OnThread(Tag.FX)
    static List<StyledSegment> markConditions(List<StyledSegment> segments, int lineStart, List<Range> ranges)
    {
        int lineEnd = lineStart + segments.stream().mapToInt(s -> s.getText().length()).sum();
        List<Range> inLine = ranges.stream().filter(r -> r.start() >= lineStart && r.end() <= lineEnd).toList();
        if (inLine.isEmpty())
        {
            return segments;
        }
        List<StyledSegment> result = new ArrayList<>();
        int segmentStart = lineStart;
        for (StyledSegment segment : segments)
        {
            int segmentEnd = segmentStart + segment.getText().length();
            int pos = segmentStart;
            for (Range range : inLine)
            {
                if (range.isMissing())
                {
                    // There is always a bracket or a semicolon before the position:
                    if (range.start() > pos && range.start() <= segmentEnd)
                    {
                        addPart(result, segment, segmentStart, pos, range.start(), null);
                        result.add(new StyledSegment(List.of(), "", ConditionPart.MISSING));
                        pos = range.start();
                    }
                }
                else if (range.start() < segmentEnd && range.end() > pos)
                {
                    int from = Math.max(pos, range.start());
                    int to = Math.min(segmentEnd, range.end());
                    addPart(result, segment, segmentStart, pos, from, null);
                    addPart(result, segment, segmentStart, from, to, ConditionPart.PRESENT);
                    pos = to;
                }
            }
            addPart(result, segment, segmentStart, pos, segmentEnd, null);
            segmentStart = segmentEnd;
        }
        return result;
    }

    @OnThread(Tag.FX)
    private static void addPart(List<StyledSegment> result, StyledSegment segment, int segmentStart, int from, int to, ConditionPart part)
    {
        if (from < to)
        {
            result.add(new StyledSegment(segment.getStyleClasses(), segment.getText().substring(from - segmentStart, to - segmentStart), part));
        }
    }
}
