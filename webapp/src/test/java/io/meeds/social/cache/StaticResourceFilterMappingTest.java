/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package io.meeds.social.cache;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Pins which paths of the social webapp go through the platform's static
 * resource filter, the one that gives a file its {@code Cache-Control}
 * lifetime. The filter is mapped by URL pattern, so a folder that no pattern
 * covers is served without any lifetime.
 */
class StaticResourceFilterMappingTest {

  private static final Path        WEBAPP          = Path.of("src", "main", "webapp");

  private static final String      FILTER_NAME     = "ResourceRequestFilter";

  private static final Set<String> FILE_EXTENSIONS = Set.of("*.css", "*.js", "*.html");

  /**
   * The files of the {@code json} folder are requested with an address that
   * carries the assets version, so the browser may keep them.
   */
  @Test
  void theJsonFilesGoThroughTheStaticResourceFilter() throws Exception {
    List<String> patterns = filterPatterns();
    List<String> files;
    try (Stream<Path> paths = Files.walk(WEBAPP.resolve("json"))) {
      files = paths.filter(Files::isRegularFile)
                   .map(path -> "/" + WEBAPP.relativize(path).toString().replace('\\', '/'))
                   .toList();
    }

    assertTrue(files.contains("/json/emojiBank.json"), "The emoji list is not in the json folder: " + files);
    for (String file : files) {
      assertTrue(isMapped(patterns, file), file + " is served without a Cache-Control lifetime");
    }
  }

  /**
   * A REST answer is not a static file: no folder or path pattern may reach
   * {@code /rest/}, and the only extensions mapped are those of the scripts,
   * style sheets and pages of the webapp.
   */
  @Test
  void theRestAnswersDoNotGoThroughTheStaticResourceFilter() throws Exception {
    for (String pattern : filterPatterns()) {
      if (pattern.startsWith("*.")) {
        assertTrue(FILE_EXTENSIONS.contains(pattern), pattern + " gives a lifetime to every path with this extension");
      } else {
        assertFalse(reachesRest(pattern), pattern + " gives a lifetime to REST answers");
      }
    }
  }

  /**
   * Whether a folder or exact path pattern takes a path under {@code /rest/}.
   */
  private static boolean reachesRest(String pattern) {
    if (pattern.endsWith("/*")) {
      String folder = pattern.substring(0, pattern.length() - 1);
      return "/rest/".startsWith(folder) || folder.startsWith("/rest/");
    }
    return pattern.startsWith("/rest/");
  }

  private static List<String> filterPatterns() throws ParserConfigurationException, SAXException, IOException {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
    factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
    List<String> patterns = new ArrayList<>();
    try (InputStream in = Files.newInputStream(WEBAPP.resolve("WEB-INF").resolve("web.xml"))) {
      NodeList mappings = factory.newDocumentBuilder().parse(in).getElementsByTagName("filter-mapping");
      for (int i = 0; i < mappings.getLength(); i++) {
        Element mapping = (Element) mappings.item(i);
        if (FILTER_NAME.equals(mapping.getElementsByTagName("filter-name").item(0).getTextContent().trim())) {
          NodeList urlPatterns = mapping.getElementsByTagName("url-pattern");
          for (int j = 0; j < urlPatterns.getLength(); j++) {
            patterns.add(urlPatterns.item(j).getTextContent().trim());
          }
        }
      }
    }
    return patterns;
  }

  /**
   * The URL pattern rules of the Servlet specification: a path prefix, an
   * extension or an exact path.
   */
  private static boolean isMapped(List<String> patterns, String path) {
    return patterns.stream().anyMatch(pattern -> {
      if (pattern.endsWith("/*")) {
        return path.startsWith(pattern.substring(0, pattern.length() - 1));
      } else if (pattern.startsWith("*.")) {
        return path.endsWith(pattern.substring(1));
      }
      return path.equals(pattern);
    });
  }

}
