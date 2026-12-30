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

import static java.util.Map.entry;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Each value a page prints into an inline script is written by a shared method,
 * or is a JSON object in its script form, a boolean, a number, or one of the
 * values listed here
 */
class PortletJspScriptValuesTest {

  private static final Path                JSP_FOLDER      = Path.of("src/main/webapp/WEB-INF/jsp");

  private static final Pattern             SCRIPT          = Pattern.compile("<script[^>]*>(.*?)</script>", Pattern.DOTALL);

  private static final Pattern             EXPRESSION      = Pattern.compile("<%=(.*?)%>", Pattern.DOTALL);

  // a whole script value, quotes included: no quote goes around it
  private static final Pattern             STRING_WRITER   =
                                                         Pattern.compile("(\\w+ == null \\? \"null\" : )?Utils\\.toScriptString\\([^()]*\\)");

  // the default of a number is a literal number of the page, never a value it reads
  private static final String              NUMBER          = "-?(0|[1-9]\\d*)(\\.\\d+)?";

  private static final Pattern             NUMBER_WRITER   =
                                                         Pattern.compile("Utils\\.toScriptNumber\\([^(),]+, (" + NUMBER + "|\"" + NUMBER
                                                             + "\")\\)");

  // the JSON objects the pages print into their scripts, accepted with the
  // replacement below, made at the print or where the page builds them
  private static final Set<String>         JSON_OBJECTS    = Set.of("headerTranslations", "params.toString()");

  private static final String              SCRIPT_FORM     = ".replace(\"<\", \"\\\\u003c\")";

  // printed as they are, when the page declares them as a boolean or a number
  private static final Set<String>         TYPED_VALUES    = Set.of("allowHiding",
                                                                    "allowUserHome",
                                                                    "badge",
                                                                    "canCreateSpace",
                                                                    "canEdit",
                                                                    "canRedactOnSpace",
                                                                    "canRegister",
                                                                    "canUpdateCenterUser",
                                                                    "containerBasedBreakPoints",
                                                                    "deactivationAllowed",
                                                                    "deletionAllowed",
                                                                    "displayCompanyName",
                                                                    "displayMobileCompanyLogo",
                                                                    "displaySiteName",
                                                                    "emailEditable",
                                                                    "hasHeaderTitle",
                                                                    "hidden",
                                                                    "isAdmin",
                                                                    "isAdministrator",
                                                                    "isExternalFeatureEnabled",
                                                                    "isFavorite",
                                                                    "isManager",
                                                                    "isMember",
                                                                    "isPublicPage",
                                                                    "isSitePage",
                                                                    "maxUploadSize",
                                                                    "membersNumber",
                                                                    "muted",
                                                                    "noThreeDots",
                                                                    "parentSpace",
                                                                    "parentSpaceId",
                                                                    "publisSiteAccessible",
                                                                    "showHiddenSubspaces",
                                                                    "siteId",
                                                                    "ssoEnabled",
                                                                    "subspacesLimit",
                                                                    "useActions");

  // the other values printed as they are, each with the reason why it needs no
  // shared method
  private static final Map<String, String> LISTED_VALUES   = Map.ofEntries(
      entry("accountDeactivated.jsp: id", "id of the block window"),
      entry("activityStream.jsp: domId", "made from the id of the block"),
      entry("activityStream.jsp: valueDomId", "made from the id of the block"),
      entry("activityStream.jsp: saveSettingsUrl", "address the server makes"),
      entry("externalOnboarding.jsp: id", "id of the block window"),
      entry("forgotPassword.jsp: id", "id of the block window"),
      entry("internalOnboarding.jsp: id", "id of the block window"),
      entry("loginForm.jsp: id", "id of the block window"),
      entry("organizationalChart.jsp: id", "a number, the page fails to render with any other text"),
      entry("parentSpaceListing.jsp: domId", "made from the id of the block"),
      entry("parentSpaceListing.jsp: valueDomId", "made from the id of the block"),
      entry("parentSpaceListing.jsp: saveSettingsUrl", "address the server makes"),
      entry("peopleList.jsp: appId", "made from the id of the block"),
      entry("peopleList.jsp: settingsDomId", "made from the id of the block"),
      entry("peopleList.jsp: saveSettingsUrl", "address the server makes"),
      entry("peopleList.jsp: settingsResourceUrl", "address the server makes"),
      entry("peopleList.jsp: usersResourceUrl", "address the server makes"),
      entry("peopleList.jsp: attributeValuesResourceUrl", "address the server makes"),
      entry("peopleList.jsp: groupsResourceUrl", "address the server makes"),
      entry("platformLogo.jsp: id", "id of the block window"),
      entry("platformLogo.jsp: portletStorageId", "id of the stored block"),
      entry("platformName.jsp: id", "id of the block window"),
      entry("platformName.jsp: URLEncoder.encode(platformName.replace(\" \", \"._.\")).replace(\"._.\", \" \")",
            "URL-encoded before it is printed"),
      entry("profileHeader.jsp: saveSettingsUrl", "address the server makes"),
      entry("registerForm.jsp: id", "id of the block window"),
      entry("sidebar.jsp: mode", "a value of an enum"),
      entry("sidebar.jsp: unreadPerSpace == null ? \"{}\" : JsonUtils.toJsonString(unreadPerSpace)",
            "script object of space ids and counts"),
      entry("sidebar.jsp: avatarUrl == null ? \"\" : avatarUrl", "address the server makes"),
      entry("sidebarLogin.jsp: id", "id of the block window"),
      entry("sidebarLogin.jsp: portletStorageId", "id of the stored block"),
      entry("sidebarLogin.jsp: backgroundFileId", "id the server gives to the stored file"),
      entry("spaceAccess.jsp: valueDomId", "a constant"),
      entry("spaceBanner.jsp: bannerUrl", "address the server makes"),
      entry("spaceCreation.jsp: domId", "made from the id of the block"),
      entry("spaceCreation.jsp: valueDomId", "made from the id of the block"),
      entry("spaceCreation.jsp: saveSettingsUrl", "address the server makes"),
      entry("spaceWidgetDescription.jsp: id", "id of the space"),
      entry("spaceWidgetDescription.jsp: publicSiteName", "site name the server makes from the space's pretty name"),
      entry("spaceWidgetManagers.jsp: spaceId", "id of the space"),
      entry("spaceWidgetMembers.jsp: spaceId", "id of the space"),
      entry("spacesList.jsp: domId", "made from the id of the block"),
      entry("spacesList.jsp: valueDomId", "made from the id of the block"),
      entry("spacesList.jsp: saveSettingsUrl", "address the server makes"),
      entry("spacesList.jsp: getSettingNameUrl", "address the server makes"),
      entry("spacesList.jsp: registrationType", "a value of an enum"),
      entry("subspacesList.jsp: appId", "made from the id of the block"),
      entry("subspacesList.jsp: headerTranslationsDomId", "made from the id of the block"),
      entry("subspacesList.jsp: saveSettingsUrl", "address the server makes"),
      entry("subspacesList.jsp: resourceUrl", "address the server makes"),
      entry("subspacesList.jsp: avatarResourceUrl", "address the server makes"),
      entry("topBarMenu.jsp: cacheId", "made from a hash the server computes"),
      entry("topBarMenu.jsp: parentNodeId", "id of a navigation node"),
      entry("topbarLogin.jsp: avatarUrl", "address the server makes"),
      entry("topbarLogin.jsp: space == null ? \"\" : space.getRegistration()", "one of the registration modes of a space"),
      entry("topbarLogin.jsp: space != null && username != null && spaceService.canViewSpace(space, username)", "a boolean"),
      entry("topbarLogin.jsp: space != null && username != null && spaceService.isPendingUser(space, username)", "a boolean"),
      entry("topbarLogin.jsp: space != null && username != null && spaceService.isInvitedUser(space, username)", "a boolean"),
      entry("topbarLogin.jsp: space != null && username != null && spaceService.canJoinSubspace(space, username)", "a boolean"),
      entry("topbarLogin.jsp: space != null && space.getParentSpaceId() != null && space.getParentSpaceId() > 0", "a boolean"));

  @Test
  void everyValuePrintedIntoAScriptIsWrittenByASharedMethodOrListed() throws IOException {
    int printed = 0;
    for (Path jsp : pages()) {
      String name = jsp.getFileName().toString();
      String content = read(jsp);
      Matcher script = SCRIPT.matcher(content);
      while (script.find()) {
        Matcher expression = EXPRESSION.matcher(script.group(1));
        while (expression.find()) {
          String value = expression.group(1).strip();
          printed++;
          assertTrue(isWritten(name, content, value) || isJsonObject(content, value) || isTyped(content, value)
                     || LISTED_VALUES.containsKey(name + ": " + value),
                     name + " prints a script value that no shared method writes: " + value);
        }
      }
    }
    assertTrue(printed > 0, "no page prints a value into a script");
  }

  @Test
  void noQuoteSurroundsAWrittenValueOrAJsonObject() throws IOException {
    for (Path jsp : pages()) {
      String name = jsp.getFileName().toString();
      String content = read(jsp);
      Matcher script = SCRIPT.matcher(content);
      while (script.find()) {
        String body = script.group(1);
        Matcher expression = EXPRESSION.matcher(body);
        while (expression.find()) {
          String value = expression.group(1).strip();
          if (isWritten(name, content, value) || isJsonObject(content, value)) {
            assertFalse(isQuote(body, expression.start() - 1) || isQuote(body, expression.end()),
                        name + " puts quotes around a written script value: " + value);
          }
        }
      }
    }
  }

  @Test
  void theSidebarLoginLinkHeaderCarriesTheSettingNameUrlEncoded() throws IOException {
    String content = read(JSP_FOLDER.resolve("portlet/sidebarLogin.jsp"));
    assertTrue(content.contains("encodedSettingName = URLEncoder.encode(String.valueOf(settingName), StandardCharsets.UTF_8)"),
               "sidebarLogin.jsp does not URL-encode the setting name");
    assertTrue(content.contains("/attachments/cmsPortlet/\" + encodedSettingName + \"/\""),
               "sidebarLogin.jsp does not put the encoded setting name in the Link header");
  }

  @Test
  void theSuggestionsAppBindsItsTypeByName() throws IOException {
    String content = read(Path.of("src/main/webapp/vue-apps/suggestions-people-space/main.js"));
    assertTrue(content.contains(":suggestions-type=\"suggestionsType\""), "main.js does not bind the suggestions type");
    assertFalse(content.contains("=\"${suggestionsType"), "main.js writes the suggestions type into its template");
  }

  @Test
  void thePlatformNameAppBindsTheNameFromItsData() throws IOException {
    String content = read(Path.of("src/main/webapp/vue-apps/platform-name/main.js"));
    assertTrue(content.contains(":platform-name=\"params\""), "main.js does not bind the platform name");
    assertFalse(content.contains("=\"${decodeName"), "main.js writes the platform name into its template");
  }

  // topbarLogo.jsp writes through its own js() method, which TopbarLogoJspTest
  // ties to the shared one
  private static boolean isWritten(String name, String content, String value) {
    if (name.equals("topbarLogo.jsp") && value.startsWith("js(") && value.endsWith(")")) {
      return true;
    }
    return (STRING_WRITER.matcher(value).matches() || NUMBER_WRITER.matcher(value).matches())
           && content.contains("org.exoplatform.social.webui.Utils");
  }

  private static boolean isJsonObject(String content, String value) {
    if (value.endsWith(SCRIPT_FORM)) {
      return JSON_OBJECTS.contains(value.substring(0, value.length() - SCRIPT_FORM.length()));
    }
    return JSON_OBJECTS.contains(value)
           && Pattern.compile("\\b" + Pattern.quote(value) + " = [^;]*" + Pattern.quote(SCRIPT_FORM) + ";").matcher(content).find();
  }

  private static boolean isTyped(String content, String value) {
    return TYPED_VALUES.contains(value)
           && Pattern.compile("\\b(boolean|Boolean|int|long|Long)\\s+" + value + "\\s*[=;]").matcher(content).find();
  }

  private static boolean isQuote(String text, int index) {
    return index >= 0 && index < text.length() && "'\"`".indexOf(text.charAt(index)) >= 0;
  }

  private static List<Path> pages() throws IOException {
    try (Stream<Path> files = Files.walk(JSP_FOLDER)) {
      return files.filter(file -> file.toString().endsWith(".jsp")).sorted().toList();
    }
  }

  private static String read(Path file) throws IOException {
    return Files.readString(file, StandardCharsets.UTF_8);
  }

}
