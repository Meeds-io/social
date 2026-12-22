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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * The burger button sits in the Topbar: it shows the Topbar's own background only as long as neither the button nor
 * the elements around it paint one, whatever the Topbar's colour, opacity or image.
 */
class SidebarButtonBackgroundTest {

  private static final Path JSP    = Path.of("src/main/webapp/WEB-INF/jsp/portlet/sidebar.jsp");

  private static final Path APP    = Path.of("src/main/webapp/vue-apps/sidebar/components/Sidebar.vue");

  private static final Path BUTTON = Path.of("src/main/webapp/vue-apps/sidebar/components/SidebarButton.vue");

  @Test
  void theSidebarPortletMarkupPaintsNoBackgroundInTheTopbar() throws Exception {
    String jsp = Files.readString(JSP, StandardCharsets.UTF_8);
    // the markup in the Topbar, the script that follows it styles the sticky sidebar, which is outside the Topbar
    int start = jsp.indexOf("<div class=\"VuetifyApp");
    int end = jsp.indexOf("document.querySelector('#ParentSiteStickyMenu')?.parentElement", start);
    assertTrue(start >= 0 && end > start);
    assertPaintsNoSurface(jsp.substring(start, end));
  }

  @Test
  void theApplicationRootAroundTheButtonPaintsNoBackground() throws Exception {
    String app = Files.readString(APP, StandardCharsets.UTF_8);
    // the opening tag only: the element holding the opened levels, inside it, keeps the Sidebar background
    int start = app.indexOf("<v-app");
    int end = app.indexOf('>', start);
    assertTrue(start >= 0 && end > start);
    assertPaintsNoSurface(app.substring(start, end));
  }

  @Test
  void theBurgerButtonPaintsNoBackground() throws Exception {
    String button = Files.readString(BUTTON, StandardCharsets.UTF_8);
    assertTrue(button.contains("HamburgerNavigationMenuLink"));
    assertPaintsNoSurface(button);
    // without its text attribute, the skin paints a v-btn with the base background
    int start = button.indexOf("<v-btn");
    int end = button.indexOf("<v-icon", start);
    assertTrue(start >= 0 && end > start);
    String attributes = button.substring(start, end).replace("\r", "");
    assertTrue(Pattern.compile("^\\s+text$", Pattern.MULTILINE).matcher(attributes).find(), "not a text button");
  }

  private static void assertPaintsNoSurface(String markup) {
    assertFalse(markup.contains("layout-side-bar"), "painted with the Sidebar background");
    assertFalse(markup.contains("layout-top-bar"), "painted with a Topbar background of its own");
  }

}
