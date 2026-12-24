/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.portlet.ActionRequest;
import javax.portlet.ActionResponse;
import javax.portlet.PortletConfig;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.RenderRequest;
import javax.portlet.ResourceRequest;
import javax.portlet.ResourceResponse;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.resources.LocaleConfig;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.config.model.ApplicationState;
import org.exoplatform.portal.config.model.PersistentApplicationState;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.search.SearchConnector;
import org.exoplatform.social.core.search.SearchService;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.social.cms.service.CMSService;
import io.meeds.social.cms.service.WindowKindService;
import io.meeds.social.hidden.service.HiddenApplicationService;
import io.meeds.social.hidden.service.HiddenApplicationService.WindowWrite;
import io.meeds.social.search.model.SearchFieldSettings;
import io.meeds.social.util.JsonUtils;

@ExtendWith(MockitoExtension.class)
class SearchFieldPortletTest {

  private static final String               TYPE     = "searchField";


  private static final String               NAME     = "window";

  private static final String               SETTINGS = "{\"spaceIds\": [12], \"contentTypes\": [\"notes\"]}";

  private final Identity                    identity = new Identity("mary");

  private final SearchFieldPortlet          portlet  = new SearchFieldPortlet();

  @Mock
  private LocaleConfigService               localeConfigService;

  @Mock
  private CMSService                        cmsService;

  @Mock
  private WindowKindService                 windowKindService;

  @Mock
  private SpaceService                      spaceService;

  @Mock
  private SearchService                     searchService;

  @Mock
  private HiddenApplicationService          hiddenApplicationService;

  @Mock
  private RenderRequest                     renderRequest;

  @Mock
  private Space                             space;

  @Mock
  private PortletConfig                     config;

  @Mock
  private ActionRequest                     request;

  @Mock
  private ActionResponse                    response;

  @Mock
  private PortletPreferences                preferences;

  @Mock
  private ResourceRequest                   resourceRequest;

  @Mock
  private ResourceResponse                  resourceResponse;

  @Mock
  private UIPortlet                         window;

  @Mock
  private LayoutService                     layoutService;

  private final Portlet                     storedPreferences = new Portlet();

  private MockedStatic<UIPortlet>           uiPortlet;

  private MockedStatic<CommonsUtils>        commonsUtils;

  private MockedStatic<ExoContainerContext> containerContext;

  @BeforeEach
  void setUp() throws PortletException {
    commonsUtils = mockStatic(CommonsUtils.class);
    commonsUtils.when(() -> CommonsUtils.getService(SpaceService.class)).thenReturn(spaceService);
    commonsUtils.when(() -> CommonsUtils.getService(SearchService.class)).thenReturn(searchService);
    commonsUtils.when(() -> CommonsUtils.getService(HiddenApplicationService.class)).thenReturn(hiddenApplicationService);
    commonsUtils.when(() -> CommonsUtils.getService(LayoutService.class)).thenReturn(layoutService);
    LocaleConfig english = mock(LocaleConfig.class);
    lenient().when(english.getLocale()).thenReturn(Locale.ENGLISH);
    lenient().when(localeConfigService.getLocalConfigs()).thenReturn(List.of(english));
    lenient().when(localeConfigService.getDefaultLocaleConfig()).thenReturn(english);
    commonsUtils.when(() -> CommonsUtils.getService(LocaleConfigService.class)).thenReturn(localeConfigService);
    containerContext = mockStatic(ExoContainerContext.class);
    containerContext.when(() -> ExoContainerContext.getService(CMSService.class)).thenReturn(cmsService);
    containerContext.when(() -> ExoContainerContext.getService(WindowKindService.class)).thenReturn(windowKindService);
    uiPortlet = mockStatic(UIPortlet.class);
    uiPortlet.when(UIPortlet::getCurrentUIPortlet).thenReturn(window);
    lenient().when(window.getStorageId()).thenReturn("12");
    ConversationState.setCurrent(new ConversationState(identity));
    when(config.getInitParameter("content-type")).thenReturn(TYPE);
    lenient().when(request.getPreferences()).thenReturn(preferences);
    lenient().when(preferences.getValue("name", null)).thenReturn(NAME);
    when(config.getInitParameter("portlet-view-dispatched-file-path")).thenReturn("/view.jsp");
    // Stubbed for the save checks to report this call: strict stubs would fail it before them
    lenient().doNothing().when(hiddenApplicationService).setHideAllowed(any(), any(), anyBoolean());
    portlet.init(config);
  }

  /** Runs the window write the save hands to the hiding service, as the service does inside its transaction */
  private void runTheWindowWrite(boolean allowed) throws Exception {
    doAnswer(invocation -> {
      invocation.getArgument(3, WindowWrite.class).write();
      return null;
    }).when(hiddenApplicationService).setHideAllowed(eq(TYPE), eq(NAME), eq(allowed), any());
    lenient().when(layoutService.existsCommitted("12")).thenReturn(true);
    when(layoutService.load(any())).thenReturn(storedPreferences);
  }

  private void verifyTheWindowSaved(String settings) throws Exception {
    verify(layoutService).save(argThat(state -> "12".equals(((PersistentApplicationState) state).getStorageId())),
                               eq(storedPreferences));
    assertEquals(JsonUtils.toJsonString(SearchFieldSettings.parse(settings)), storedPreferences.getValue("settings"));
    verify(preferences, never()).setValue(any(), any());
    verify(preferences, never()).store();
    verifyNoHidingWriteOutsideTheSave();
  }

  /** A save writes Allow hiding in the transaction of the window write, which the three-argument call is outside */
  private void verifyNoHidingWriteOutsideTheSave() {
    verify(hiddenApplicationService, never()).setHideAllowed(any(), any(), anyBoolean());
  }

  @AfterEach
  void tearDown() {
    ConversationState.setCurrent(null);
    uiPortlet.close();
    containerContext.close();
    commonsUtils.close();
  }

  @Test
  void shouldAnswerTheStoredPlaceholderWithItsEmoji() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    ByteArrayOutputStream answer = new ByteArrayOutputStream();
    when(resourceRequest.getPreferences()).thenReturn(preferences);
    when(resourceResponse.getPortletOutputStream()).thenReturn(answer);
    when(preferences.getValue("settings", null)).thenReturn("{\"placeholder\": {\"en\": \"\u00e9t\u00e9 \uD83D\uDC4B\"}}");

    portlet.serveResource(resourceRequest, resourceResponse);

    JSONObject settings = new JSONObject(answer.toString(StandardCharsets.UTF_8)).getJSONObject("settings");
    assertEquals("\u00e9t\u00e9 \uD83D\uDC4B", settings.getJSONObject("placeholder").getString("en"));
    verify(resourceResponse).setProperty("Cache-Control", "private, no-store");
  }

  /** The settings are the editor's: anyone else is refused, and no answer is cached */
  @Test
  void shouldAnswerTheSettingsToAnEditorOnly() throws Exception {
    when(resourceRequest.getPreferences()).thenReturn(preferences);

    portlet.serveResource(resourceRequest, resourceResponse);

    verify(resourceResponse).setProperty(ResourceResponse.HTTP_STATUS_CODE, "403");
    verify(resourceResponse).setProperty("Cache-Control", "private, no-store");
    verify(resourceResponse, never()).getPortletOutputStream();
  }

  @Test
  void shouldKeepTheSelectedSpacesTheEditorCannotSee() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    // 15 was deleted since
    when(preferences.getValue("settings", null)).thenReturn("{\"spaceIds\": [12, 15, 13]}");
    when(spaceService.getSpaceById(12)).thenReturn(space);
    Space other = mock(Space.class);
    when(spaceService.getSpaceById(13)).thenReturn(other);
    when(spaceService.isMember(other, "mary")).thenReturn(false);
    when(spaceService.getSpaceById(15)).thenReturn(null);
    when(space.getId()).thenReturn("12");
    when(spaceService.isMember(space, "mary")).thenReturn(true);
    memberSpace(14);
    when(request.getParameter("settings")).thenReturn("{\"spaceIds\": [14]}");
    runTheWindowWrite(false);

    portlet.processAction(request, response);

    verifyTheWindowSaved("{\"spaceIds\": [14, 13]}");
  }

  @Test
  void shouldRefuseAChosenSpaceThatIsGoneOrNotTheEditors() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    memberSpace(14);
    Space other = mock(Space.class);
    when(spaceService.getSpaceById(13)).thenReturn(other);
    when(spaceService.isMember(other, "mary")).thenReturn(false);
    when(spaceService.getSpaceById(15)).thenReturn(null);
    when(request.getParameter("settings")).thenReturn("{\"spaceIds\": [14, 13]}", "{\"spaceIds\": [14, 15]}");

    assertThrows(PortletException.class, () -> portlet.processAction(request, response));
    assertThrows(PortletException.class, () -> portlet.processAction(request, response));
    verify(preferences, never()).setValue(any(), any());
    verify(preferences, never()).store();
    verify(hiddenApplicationService, never()).setHideAllowed(any(), any(), anyBoolean(), any());
  }

  @Test
  void shouldRemoveTheSelectedSpacesTheEditorCannotSeeWhenAsked() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    // 13 is kept without the removal, as shouldKeepTheSelectedSpacesTheEditorCannotSee shows
    when(preferences.getValue("settings", null)).thenReturn("{\"spaceIds\": [13]}");
    Space other = mock(Space.class);
    lenient().when(spaceService.getSpaceById(13)).thenReturn(other);
    lenient().when(spaceService.isMember(other, "mary")).thenReturn(false);
    memberSpace(14);
    when(request.getParameter("settings")).thenReturn("{\"spaceIds\": [14]}");
    when(request.getParameter("other_spaces")).thenReturn("remove");
    runTheWindowWrite(false);

    portlet.processAction(request, response);

    verifyTheWindowSaved("{\"spaceIds\": [14]}");
  }

  /**
   * The drawer refuses what the layout tools refuse: social's one check per
   * application, which layout's SearchFieldSettingsPlugin also calls
   */
  @Test
  void shouldRefuseWhatTheLayoutToolsRefuse() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    enabledContentType("notes");
    for (String settings : List.of("{\"contentTypes\": [\"news\"]}",
                                   "{\"placeholder\": {\"en\": \"" + "a".repeat(256) + "\"}}",
                                   "{\"placeholder\": {\"xx\": \"Find\", \"en\": \"Find\"}}",
                                   "{\"placeholder\": {\"fr\": \"Chercher\"}}")) {
      when(request.getParameter("settings")).thenReturn(settings);
      assertThrows(PortletException.class, () -> portlet.processAction(request, response), settings);
    }
    verify(preferences, never()).store();
    verify(hiddenApplicationService, never()).setHideAllowed(any(), any(), anyBoolean(), any());
  }

  @Test
  void shouldSaveTheSettings() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    memberSpace(12);
    enabledContentType("notes");
    when(request.getParameter("settings")).thenReturn(SETTINGS);
    runTheWindowWrite(false);

    portlet.processAction(request, response);

    verifyTheWindowSaved(SETTINGS);
  }

  /** A failing save writes the window nowhere else: the portal stages nothing for its own store */
  @Test
  void shouldStageNothingWhenTheSaveFails() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    when(request.getParameter("settings")).thenReturn("{\"allowHiding\": true}");
    doThrow(new IllegalStateException("Cannot write the setting")).when(hiddenApplicationService)
                                                                    .setHideAllowed(eq(TYPE), eq(NAME), eq(true), any());

    assertThrows(IllegalStateException.class, () -> portlet.processAction(request, response));

    verify(preferences, never()).setValue(any(), any());
    verify(preferences, never()).store();
    verify(layoutService, never()).save(any(ApplicationState.class), any(Portlet.class));
    verifyNoHidingWriteOutsideTheSave();
  }

  /**
   * Allow hiding is kept by the window's name, which a draft shares with its
   * live window, so that users get it at once; the window keeps its name and
   * its users' choices, and its settings carry the option to a copy
   */
  @Test
  void shouldApplyTheHidingToUsersByTheWindowName() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    when(request.getParameter("settings")).thenReturn("{\"allowHiding\": true}", "{\"allowHiding\": false}");

    doAnswer(invocation -> {
      invocation.getArgument(3, WindowWrite.class).write();
      return null;
    }).when(hiddenApplicationService).setHideAllowed(eq(TYPE), eq(NAME), anyBoolean(), any());
    lenient().when(layoutService.existsCommitted("12")).thenReturn(true);
    when(layoutService.load(any())).thenReturn(storedPreferences);

    portlet.processAction(request, response);
    verify(hiddenApplicationService).setHideAllowed(eq(TYPE), eq(NAME), eq(true), any());
    assertEquals(JsonUtils.toJsonString(SearchFieldSettings.parse("{\"allowHiding\": true}")), storedPreferences.getValue("settings"));

    // Turned off, the service clears every user's choice
    portlet.processAction(request, response);
    verify(hiddenApplicationService).setHideAllowed(eq(TYPE), eq(NAME), eq(false), any());
    assertEquals(JsonUtils.toJsonString(SearchFieldSettings.parse("{\"allowHiding\": false}")), storedPreferences.getValue("settings"));
    verify(layoutService, times(2)).save(any(), eq(storedPreferences));
    verify(preferences, never()).store();
    verifyNoHidingWriteOutsideTheSave();
  }

  /** A new window, a copy or a shared-layout window takes the option its settings carry, at its first display */
  @Test
  void shouldTakeTheHidingOfItsSettingsAtItsFirstDisplay() {
    when(preferences.getValue("settings", null)).thenReturn("{}", "{\"allowHiding\": true}");

    portlet.postSettingInit(preferences, NAME);
    verify(hiddenApplicationService, never()).setHideAllowed(any(), any(), anyBoolean());

    portlet.postSettingInit(preferences, NAME);
    verify(hiddenApplicationService).setHideAllowed(TYPE, NAME, true);
  }

  /** The page and the drawer show the option kept by name, not the one the settings still carry */
  @Test
  void shouldShowTheHidingKeptByTheWindowName() {
    when(preferences.getValue("settings", null)).thenReturn("{\"allowHiding\": true}");
    when(hiddenApplicationService.isHideAllowed(TYPE, NAME)).thenReturn(false, true);
    when(hiddenApplicationService.canView(TYPE, NAME, "mary")).thenReturn(true);

    assertTrue(SearchFieldPortlet.getSettingsJson(preferences, NAME, "mary", false).contains("\"allowHiding\":false"));
    assertTrue(SearchFieldPortlet.getSettingsJson(preferences, NAME, "mary", false).contains("\"allowHiding\":true"));
  }

  /** A name written by hand may record a block the reader cannot see: only its viewers and editors learn its option */
  @Test
  void shouldTellTheHidingKeptByNameToAViewerOrAnEditorOfTheBlockOnly() {
    when(preferences.getValue("settings", null)).thenReturn("{\"allowHiding\": false}");
    lenient().when(hiddenApplicationService.isHideAllowed(TYPE, NAME)).thenReturn(true);

    assertTrue(SearchFieldPortlet.getSettingsJson(preferences, NAME, "john", false).contains("\"allowHiding\":false"));
    assertTrue(SearchFieldPortlet.getSettingsJson(preferences, NAME, null, false).contains("\"allowHiding\":false"));
    assertTrue(SearchFieldPortlet.getSettingsJson(preferences, NAME, "john", true).contains("\"allowHiding\":true"));
  }

  @Test
  void shouldGiveNoHideButtonToAReaderWhoCannotViewTheBlock() {
    when(renderRequest.getRemoteUser()).thenReturn("john");
    lenient().when(renderRequest.getPreferences()).thenReturn(preferences);
    lenient().when(preferences.getValue("settings", null)).thenReturn("{\"allowHiding\": true}");
    when(hiddenApplicationService.isHideAllowed(TYPE, NAME)).thenReturn(true);

    portlet.setViewRequestAttributes(NAME, renderRequest, null);
    verify(renderRequest).setAttribute("allowHiding", false);
    verify(renderRequest).setAttribute("hidden", false);
    verify(hiddenApplicationService, never()).isHidden(any(), any(), any());
  }

  @Test
  void shouldHideFromAViewerAFieldLimitedToSpacesTheyAreNotIn() {
    Space other = mock(Space.class);
    when(preferences.getValue("settings", null)).thenReturn("{\"spaceIds\": [13]}");
    when(spaceService.getSpaceById(13)).thenReturn(other);
    when(spaceService.isMember(other, "mary")).thenReturn(false);

    assertFalse(SearchFieldPortlet.isShownTo(preferences, "mary", false));
    assertFalse(SearchFieldPortlet.isShownTo(preferences, null, false));
    assertTrue(SearchFieldPortlet.isShownTo(preferences, "mary", true));
  }

  @Test
  void shouldShowAFieldToAMemberOfOneOfItsSpacesOrWhenItsSpacesAreGone() {
    when(preferences.getValue("settings", null)).thenReturn("{\"spaceIds\": [12, 13]}", "{\"spaceIds\": [15]}", "{}");
    memberSpace(12);
    when(spaceService.getSpaceById(13)).thenReturn(mock(Space.class));
    when(spaceService.getSpaceById(15)).thenReturn(null);

    assertTrue(SearchFieldPortlet.isShownTo(preferences, "mary", false));
    assertTrue(SearchFieldPortlet.isShownTo(preferences, "mary", false));
    assertTrue(SearchFieldPortlet.isShownTo(preferences, "mary", false));
  }

  @Test
  void shouldRenderNothingToAViewerOutsideItsSpacesButAllOnADraftSite() throws PortletException {
    Space other = mock(Space.class);
    when(renderRequest.getPreferences()).thenReturn(preferences);
    when(renderRequest.getRemoteUser()).thenReturn("mary");
    when(preferences.getValue("settings", null)).thenReturn("{\"spaceIds\": [13]}");
    when(spaceService.getSpaceById(13)).thenReturn(other);
    when(spaceService.isMember(other, "mary")).thenReturn(false);

    portlet.setViewRequestAttributes(NAME, renderRequest, null);
    verify(renderRequest).setAttribute("shown", false);

    // Its editors work on a draft site, where no window grants them its settings right
    SearchFieldPortlet draftSitePortlet = new SearchFieldPortlet() {
      @Override
      protected boolean isDraftSite() {
        return true;
      }
    };
    draftSitePortlet.init(config);
    draftSitePortlet.setViewRequestAttributes(NAME, renderRequest, null);
    verify(renderRequest).setAttribute("shown", true);
  }

  private void enabledContentType(String name) {
    SearchConnector connector = mock(SearchConnector.class);
    when(connector.getName()).thenReturn(name);
    when(searchService.getEnabledConnectors("mary")).thenReturn(Set.of(connector));
  }

  private Space memberSpace(long id) {
    Space chosen = mock(Space.class);
    lenient().when(chosen.getId()).thenReturn(String.valueOf(id));
    when(spaceService.getSpaceById(id)).thenReturn(chosen);
    when(spaceService.isMember(chosen, "mary")).thenReturn(true);
    return chosen;
  }

  @Test
  void shouldTellWhetherTheUserHidTheWindowFromTheHidingKeptByName() {
    when(renderRequest.getRemoteUser()).thenReturn("mary");
    lenient().when(renderRequest.getPreferences()).thenReturn(preferences);
    lenient().when(preferences.getValue("settings", null)).thenReturn("{\"allowHiding\": true}");
    when(hiddenApplicationService.isHideAllowed(TYPE, NAME)).thenReturn(false, true);
    when(hiddenApplicationService.isHidden(TYPE, NAME, "mary")).thenReturn(true);
    when(hiddenApplicationService.canView(TYPE, NAME, "mary")).thenReturn(true);

    portlet.setViewRequestAttributes(NAME, renderRequest, null);
    verify(renderRequest).setAttribute("allowHiding", false);
    verify(renderRequest).setAttribute("hidden", false);
    portlet.setViewRequestAttributes(NAME, renderRequest, null);
    verify(renderRequest).setAttribute("allowHiding", true);
    verify(renderRequest).setAttribute("hidden", true);
  }

  @Test
  void shouldRefuseAUserWhoCannotEditTheWindow() throws Exception {
    lenient().when(request.getParameter("settings")).thenReturn(SETTINGS);

    assertThrows(PortletException.class, () -> portlet.processAction(request, response));
    ConversationState.setCurrent(null);
    assertThrows(PortletException.class, () -> portlet.processAction(request, response));
    verify(preferences, never()).store();
    verify(hiddenApplicationService, never()).setHideAllowed(any(), any(), anyBoolean(), any());
  }

  @Test
  void shouldRefuseSettingsItCannotUseWhole() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    String spaceIds = IntStream.rangeClosed(1, 101).mapToObj(String::valueOf).collect(Collectors.joining(","));
    when(request.getParameter("settings")).thenReturn(null, "{not json", "{\"spaceIds\": [" + spaceIds + "]}");

    for (int i = 0; i < 3; i++) {
      assertThrows(PortletException.class, () -> portlet.processAction(request, response));
    }
    verify(preferences, never()).setValue(any(), any());
    verify(preferences, never()).store();
    verify(hiddenApplicationService, never()).setHideAllowed(any(), any(), anyBoolean(), any());
  }

  @Test
  void shouldNameTheSelectedSpacesToTheirMembersOnly() {
    when(preferences.getValue("settings", null)).thenReturn(SETTINGS);
    when(spaceService.getSpaceById(12)).thenReturn(space);
    when(spaceService.isMember(space, "mary")).thenReturn(true);
    when(space.getId()).thenReturn("12");
    when(space.getDisplayName()).thenReturn("Legal");

    assertTrue(SearchFieldPortlet.getSettingsJson(preferences, NAME, "mary", false).contains("Legal"));
    assertFalse(SearchFieldPortlet.getSettingsJson(preferences, NAME, "john", false).contains("Legal"));
    assertFalse(SearchFieldPortlet.getSettingsJson(preferences, NAME, null, false).contains("Legal"));
  }

  /** The page never holds the id of a space its user isn't a member of; the editor is told how many there are */
  @Test
  void shouldSendTheSelectedSpacesOfTheUserAlone() {
    // 15 was deleted since: it is no other space
    when(preferences.getValue("settings", null)).thenReturn("{\"spaceIds\": [12, 13, 15]}");
    when(spaceService.getSpaceById(12)).thenReturn(space);
    Space other = mock(Space.class);
    when(spaceService.getSpaceById(13)).thenReturn(other);
    when(spaceService.isMember(other, "mary")).thenReturn(false);
    when(spaceService.getSpaceById(15)).thenReturn(null);
    when(spaceService.isMember(space, "mary")).thenReturn(true);
    when(space.getId()).thenReturn("12");

    JSONObject member = new JSONObject(SearchFieldPortlet.getSettingsJson(preferences, NAME, "mary", true));
    assertEquals("[12]", member.getJSONObject("settings").getJSONArray("spaceIds").toString());
    assertTrue(member.getBoolean("limitedToSpaces"));
    assertEquals(1, member.getInt("otherSpaces"));

    JSONObject reader = new JSONObject(SearchFieldPortlet.getSettingsJson(preferences, NAME, "mary", false));
    assertEquals(0, reader.getInt("otherSpaces"));

    JSONObject visitor = new JSONObject(SearchFieldPortlet.getSettingsJson(preferences, NAME, null, false));
    assertEquals(0, visitor.getJSONObject("settings").getJSONArray("spaceIds").length());
    assertTrue(visitor.getBoolean("limitedToSpaces"));
  }

  @Test
  void shouldSearchEverywhereWhenEverySelectedSpaceWasDeleted() {
    when(preferences.getValue("settings", null)).thenReturn("{\"spaceIds\": [15]}");
    when(spaceService.getSpaceById(15)).thenReturn(null);

    JSONObject json = new JSONObject(SearchFieldPortlet.getSettingsJson(preferences, NAME, "mary", true));
    assertFalse(json.getBoolean("limitedToSpaces"));
    assertEquals(0, json.getInt("otherSpaces"));
  }

  @Test
  void shouldSearchEverywhereWhenTheStoredSettingsCannotBeRead() {
    when(preferences.getValue("settings", null)).thenReturn("{not json");

    JSONObject json = new JSONObject(SearchFieldPortlet.getSettingsJson(preferences, NAME, "mary", true));
    assertEquals(0, json.getJSONObject("settings").getJSONArray("spaceIds").length());
    assertFalse(json.getBoolean("limitedToSpaces"));
    assertEquals(0, json.getJSONArray("spaces").length());
    assertEquals(NAME, json.getString("name"));
  }

}
