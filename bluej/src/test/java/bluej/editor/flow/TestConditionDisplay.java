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
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import bluej.Config;
import bluej.editor.base.TextLine;
import bluej.editor.base.TextLine.StyledSegment;
import bluej.parser.InitConfig;
import bluej.prefmgr.PrefMgr;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Path;
import javafx.stage.Stage;

/**
 * Checks that the placeholder for a missing condition does not confuse the
 * conversion between columns and positions on screen.
 */
public class TestConditionDisplay extends FXTest
{
    private static final String CONTENT = "for (;;) { if () { x(); } }";

    private TextLine plain;
    private TextLine marked;

    @Override
    public void start(Stage stage) throws Exception
    {
        super.start(stage);
        InitConfig.init();
        Config.loadFXFonts();
        plain = new TextLine(false);
        marked = new TextLine(false);
        VBox root = new VBox(plain, marked);
        Scene scene = new Scene(root, 800, 200);
        Config.addEditorStylesheets(scene);
        ReadOnlyStringWrapper fontCSS = new ReadOnlyStringWrapper("-fx-font-size: 12pt;" + PrefMgr.getEditorFontFamilyCSS());
        List<StyledSegment> segments = List.of(new StyledSegment(List.of("token-default"), CONTENT));
        plain.setText(segments, 0, true, fontCSS);
        marked.setText(ConditionFinder.markConditions(segments, 0, ConditionFinder.find(CONTENT)), 0, true, fontCSS);
        stage.setScene(scene);
        stage.show();
    }

    private static double caretX(TextLine line, int column)
    {
        return new Path(line.getCaretShape(column)).getBoundsInLocal().getCenterX();
    }

    @Test
    public void testColumns()
    {
        fx_(() -> {
            double placeholderWidth = marked.lookup(".condition-placeholder").getBoundsInParent().getWidth();
            assertTrue("Placeholder width " + placeholderWidth, placeholderWidth > 15);
            int first = CONTENT.indexOf(";;") + 1;
            int second = CONTENT.indexOf("()") + 1;
            for (int column = 0; column <= CONTENT.length(); column++)
            {
                int placeholdersBefore = (column > first ? 1 : 0) + (column > second ? 1 : 0);
                double x = caretX(marked, column);
                assertEquals("Column " + column, caretX(plain, column) + placeholdersBefore * placeholderWidth, x, 1.5);
                assertEquals(column, marked.getColumnAt(new Point2D(x, 5)));
            }
            // Clicking on either half of the placeholder should allow typing the condition:
            double start = caretX(marked, second);
            assertEquals(second, marked.getColumnAt(new Point2D(start + placeholderWidth * 0.25, 5)));
            assertEquals(second, marked.getColumnAt(new Point2D(start + placeholderWidth * 0.75, 5)));

            // The closing bracket on its own, without the placeholder:
            Bounds bracket = new Path(marked.getRangeShape(second, second + 1)).getBoundsInLocal();
            assertTrue("Range shape " + bracket, bracket.getMinX() > start + placeholderWidth * 0.75);
            assertTrue("Range shape " + bracket, bracket.getWidth() < placeholderWidth);
            // Same height, so that lines don't move when a placeholder appears:
            assertEquals(plain.getHeight(), marked.getHeight(), 0.6);
        });
    }
}
