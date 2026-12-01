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
package io.meeds.social.portlet;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Reads the deployed {@code portlet.xml}: layout reads the
 * {@code layout-protected-preferences} init-param from it, and no Java code of
 * this repo does, so the descriptor itself is what pins the names the layout
 * API must neither write nor return.
 */
class PortletProtectedPreferencesTest {

  private static final String PROTECTED_PREFERENCES_PARAM = "layout-protected-preferences";

  @Test
  void subspacesListProtectsShowHiddenSubspaces() throws Exception {
    assertTrue(protectedPreferences("SubspacesList").contains(SubspacesListPortlet.SHOW_HIDDEN_SUBSPACES_PREFERENCE));
  }

  @Test
  void peopleListProtectsItsGroupFilterAndItsGuestRestriction() throws Exception {
    Set<String> protectedPreferences = protectedPreferences("PeopleList");
    assertTrue(protectedPreferences.contains(PeopleListPortlet.GROUP_FILTER_PREFERENCE));
    assertTrue(protectedPreferences.contains(PeopleListPortlet.GUEST_RESTRICTION_PREFERENCE));
    assertTrue(protectedPreferences.contains(PeopleListPortlet.ATTRIBUTE_FILTER_PREFERENCE));
  }

  /**
   * The template markers stay plain preferences: layout strips the protected
   * names from its preference plugin's output on every template path, so a
   * protected marker would never reach a directory made from a template, which
   * would then list everyone.
   */
  @Test
  void peopleListTemplateMarkersAreNotProtected() throws Exception {
    Set<String> protectedPreferences = protectedPreferences("PeopleList");
    assertFalse(protectedPreferences.contains(PeopleListPortlet.GROUPS_TO_SET_PREFERENCE));
    assertFalse(protectedPreferences.contains(PeopleListPortlet.ATTRIBUTE_FILTER_TO_SET_PREFERENCE));
  }

  private Set<String> protectedPreferences(String portletName) throws Exception {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    Document descriptor = factory.newDocumentBuilder().parse(new File("src/main/webapp/WEB-INF/portlet.xml"));
    NodeList portlets = descriptor.getElementsByTagName("portlet");
    for (int i = 0; i < portlets.getLength(); i++) {
      Element portlet = (Element) portlets.item(i);
      if (portletName.equals(text(portlet, "portlet-name"))) {
        NodeList initParams = portlet.getElementsByTagName("init-param");
        for (int j = 0; j < initParams.getLength(); j++) {
          Element initParam = (Element) initParams.item(j);
          if (PROTECTED_PREFERENCES_PARAM.equals(text(initParam, "name"))) {
            return Arrays.stream(text(initParam, "value").split(","))
                         .map(String::trim)
                         .collect(Collectors.toSet());
          }
        }
        return Set.of();
      }
    }
    throw new IllegalStateException("No portlet named " + portletName + " in portlet.xml");
  }

  private String text(Element parent, String tagName) {
    NodeList nodes = parent.getElementsByTagName(tagName);
    return nodes.getLength() == 0 ? null : nodes.item(0).getTextContent().trim();
  }
}
