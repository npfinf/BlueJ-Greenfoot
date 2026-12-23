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
package bluej.utility.javafx;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import bluej.Config;
import bluej.utility.Debug;
import javafx.scene.paint.Color;
import threadchecker.OnThread;
import threadchecker.Tag;

/**
 * Gives Java code access to the colours defined in theme.css, for those parts of the
 * interface which are drawn on a canvas and thus cannot be styled by CSS.
 */
@OnThread(Tag.FX)
public class ThemeColors
{
    private static final Pattern DEFINITION = Pattern.compile("^\\s*(bj-[a-z-]+)\\s*:\\s*(#[0-9A-Fa-f]{6}(?:[0-9A-Fa-f]{2})?)\\s*;", Pattern.MULTILINE);

    private static Map<String, Color> colors;

    /**
     * Gets the colour with the given name (e.g. "bj-accent").
     *
     * @return The colour, or grey (plus a logged error) if theme.css does not define it.
     */
    public static Color get(String name)
    {
        if (colors == null)
        {
            colors = load(Config.getStylesheetFile("theme"));
        }
        Color color = colors.get(name);
        if (color == null)
        {
            Debug.reportError("Colour missing from theme.css: " + name);
            color = Color.GRAY;
            // Only report each colour once:
            colors.put(name, color);
        }
        return color;
    }

    private static Map<String, Color> load(File file)
    {
        Map<String, Color> result = new HashMap<>();
        try
        {
            Matcher matcher = DEFINITION.matcher(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            while (matcher.find())
            {
                result.put(matcher.group(1), Color.web(matcher.group(2)));
            }
        }
        catch (IOException e)
        {
            Debug.reportError("Could not read colours", e);
        }
        return result;
    }
}
