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

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import bluej.editor.flow.ConditionFinder.Range;

public class ConditionFinderTest
{
    /**
     * @param expected The source, with each part of a condition in «».
     *                 «» without content stands for a missing condition.
     */
    private static void check(String expected)
    {
        String source = expected.replace("«", "").replace("»", "");
        StringBuilder actual = new StringBuilder();
        int pos = 0;
        for (Range range : ConditionFinder.find(source))
        {
            actual.append(source, pos, range.start()).append('«');
            actual.append(source, range.start(), range.end()).append('»');
            pos = range.end();
        }
        actual.append(source.substring(pos));
        assertEquals(expected, actual.toString());
    }

    @Test
    public void testPresent()
    {
        check("if («a < b») { x(); } else if («f(1, (2))») y();");
        check("while(«true»){}");
        check("do { x(); } while ( «a && b» );");
        check("for (int i = 0; «i < 10»; i++) {}");
    }

    @Test
    public void testMissing()
    {
        check("if («») {}");
        check("if («»  ) {}");
        check("while («»/* todo */) {}");
        check("while («»\n) {}");
        check("do {} while («»);");
        check("for (int i = 0;«» ; i++) {}");
        check("for (;«»;) {}");
    }

    @Test
    public void testNoCondition()
    {
        check("for (String s : list) {}");
        check("for () {}");
        check("switch (x) {}");
        check("foo(); iff(x); synchronized (this) {}");
        check("// if () while (x)\n/* if (y) \n while () */ String s = \"if ()\";");
        check("String s = \"\"\"\n if ()\n while (x)\n\"\"\";");
    }

    @Test
    public void testIncompleteCode()
    {
        check("");
        check("if");
        check("if (");
        check("if (a {\n foo();\n}\nvoid f() {}");
        check("if (a \n foo();\n while («b») {}");
        check("for (int i = 0; i < 10) {}\nif («») {}");
        check("while (f(a) }\n if («b») {}");
    }

    @Test
    public void testSeveralLines()
    {
        check("if («a»\n    «&& b» // why\n    «&& c») {}");
        check("for (int i = 0;\n  «i < 5»;\n i++) {}");
        check("if («s.equals(\"\"\"»\n«  x»\n«\"\"\")») {}");
    }

    @Test
    public void testLambda()
    {
        check("if («l.stream().anyMatch(x -> { if (x) return true; return false; })») {}");
    }
}
