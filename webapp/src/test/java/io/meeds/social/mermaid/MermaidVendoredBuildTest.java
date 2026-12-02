/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package io.meeds.social.mermaid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * SHARED/mermaid changes nothing of the page's own while Mermaid loads or
 * draws (EXO-93777): the vendored build names no global {@code define}, so
 * its UMD libraries never hand themselves to RequireJS, and the loader
 * never hides or replaces {@code window.define}, which left any module
 * another feature loaded meanwhile undefined.
 */
class MermaidVendoredBuildTest {

  /** The vendored Mermaid build, from the webapp module's directory. */
  private static final Path    LIB         = Path.of("src", "main", "webapp", "js", "lib", "mermaid-11.17.2");

  /** The SHARED/mermaid loader. */
  private static final Path    LOADER      = Path.of("src", "main", "webapp", "js", "mermaidLoader.js");

  /** A free {@code define} identifier: not a property, not part of a longer name. */
  private static final Pattern FREE_DEFINE = Pattern.compile("(?<![\\w.$])define(?![\\w$])");

  /** The UMD tests the README's rename leaves, one per bundled UMD library. */
  private static final Pattern RENAMED_UMD = Pattern.compile("typeof __mermaidNoAmd(?:\\)\\[0\\]==\"f\"|==\"function\")");

  /**
   * No shipped module names a free {@code define}, and the 13 UMD tests of
   * Mermaid 11.17.2 are there, renamed. Mutants: one chunk left as npm ships
   * it; a site renamed to something else.
   *
   * @throws IOException when the build cannot be read
   */
  @Test
  void theVendoredBuildNamesNoGlobalDefine() throws IOException {
    List<String> offending = new ArrayList<>();
    int renamed = 0;
    try (Stream<Path> files = Files.walk(LIB)) {
      for (Path file : files.filter(path -> path.toString().endsWith(".mjs")).toList()) {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        Matcher matcher = FREE_DEFINE.matcher(text);
        while (matcher.find()) {
          offending.add(file.getFileName() + "@" + matcher.start());
        }
        Matcher umd = RENAMED_UMD.matcher(text);
        while (umd.find()) {
          renamed++;
        }
      }
    }
    assertTrue(offending.isEmpty(), () -> "a free define in " + offending + ": run the README's rename");
    assertEquals(13, renamed, "the UMD tests of Mermaid 11.17.2, renamed");
  }

  /**
   * The loader reads, sets and redefines no {@code define} of the page.
   * Mutant: the former guard restored.
   *
   * @throws IOException when the loader cannot be read
   */
  @Test
  void theLoaderLeavesThePagesDefineAlone() throws IOException {
    String code = Files.readString(LOADER, StandardCharsets.UTF_8)
                       .replaceAll("(?s)/\\*.*?\\*/", "")
                       .replaceAll("//[^\\n]*", "");
    assertFalse(FREE_DEFINE.matcher(code).find(), "no define in the loader's code");
    assertFalse(code.contains("window.define") || code.contains("'define'"), "window.define untouched");
  }
}
