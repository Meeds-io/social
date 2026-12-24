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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

import javax.portlet.ActionRequest;
import javax.portlet.ActionResponse;
import javax.portlet.PortletConfig;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.ResourceRequest;
import javax.portlet.ResourceResponse;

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
import org.exoplatform.social.webui.Utils;

import io.meeds.social.cms.service.CMSService;
import io.meeds.social.cms.service.WindowKindService;
import io.meeds.social.hidden.service.HiddenApplicationService;
import io.meeds.social.hidden.service.HiddenApplicationService.WindowWrite;
import io.meeds.social.util.JsonUtils;
import io.meeds.social.welcome.model.WelcomeMessageSettings;

@ExtendWith(MockitoExtension.class)
class WelcomeMessagePortletTest {

  private static final String               TYPE     = "welcomeMessage";


  private static final String               NAME     = "window";

  private static final String               SETTINGS = "{\"allowHiding\": true}";

  private final Identity                    identity = new Identity("mary");

  private final WelcomeMessagePortlet       portlet  = new WelcomeMessagePortlet();

  @Mock
  private LocaleConfigService               localeConfigService;

  @Mock
  private CMSService                        cmsService;

  @Mock
  private WindowKindService                 windowKindService;

  @Mock
  private HiddenApplicationService          hiddenApplicationService;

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

  private MockedStatic<Utils>               utils;

  private MockedStatic<UIPortlet>           uiPortlet;

  private MockedStatic<CommonsUtils>        commonsUtils;

  private MockedStatic<ExoContainerContext> containerContext;

  @BeforeEach
  void setUp() throws PortletException {
    commonsUtils = mockStatic(CommonsUtils.class);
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
    utils = mockStatic(Utils.class);
    utils.when(Utils::getViewerIdentityId).thenReturn("1");
    uiPortlet = mockStatic(UIPortlet.class);
    uiPortlet.when(UIPortlet::getCurrentUIPortlet).thenReturn(window);
    lenient().when(window.getStorageId()).thenReturn("12");
    ConversationState.setCurrent(new ConversationState(identity));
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
    lenient().when(layoutService.load(any())).thenReturn(storedPreferences);
  }

  private void verifyTheWindowSaved(String settings) throws Exception {
    verify(layoutService).save(argThat(state -> "12".equals(((PersistentApplicationState) state).getStorageId())),
                               eq(storedPreferences));
    assertEquals(JsonUtils.toJsonString(WelcomeMessageSettings.parse(settings)), storedPreferences.getValue("settings"));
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
    utils.close();
    containerContext.close();
    commonsUtils.close();
  }

  /**
   * The drawer refuses what the layout tools refuse: social's one check per
   * application, which layout's WelcomeMessageSettingsPlugin also calls
   */
  @Test
  void shouldRefuseWhatTheLayoutToolsRefuse() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    for (String settings : List.of("{\"mobile\": {\"avatarSize\": 72}}",
                                   "{\"desktop\": {\"avatarSize\": 24}}",
                                   "{\"desktop\": {\"subtitle\": {\"en\": \"" + "a".repeat(256) + "\"}}}",
                                   "{\"desktop\": {\"text\": \"custom\", \"customText\": {\"fr\": \"Salut\"}}}")) {
      when(request.getParameter("settings")).thenReturn(settings);
      assertThrows(PortletException.class, () -> portlet.processAction(request, response), settings);
    }
    verify(preferences, never()).store();
  }

  @Test
  void shouldSaveTheSettingsAndKeepTheName() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    when(request.getParameter("settings")).thenReturn(SETTINGS);
    runTheWindowWrite(true);

    portlet.processAction(request, response);

    // Kept by the name, which a draft shares with its live window: users get it at once
    verify(hiddenApplicationService).setHideAllowed(eq(TYPE), eq(NAME), eq(true), any());
    verifyTheWindowSaved(SETTINGS);
  }

  /** A window removed while its save runs fails the save, so that the option rolls back with it */
  @Test
  void shouldFailTheSaveOfAWindowRemovedMeanwhile() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    when(request.getParameter("settings")).thenReturn(SETTINGS);
    runTheWindowWrite(true);
    when(layoutService.existsCommitted("12")).thenReturn(false);

    assertThrows(IllegalStateException.class, () -> portlet.processAction(request, response));
    verify(layoutService, never()).save(any(ApplicationState.class), any(Portlet.class));
    verifyNoHidingWriteOutsideTheSave();
  }

  /** A failing save writes the window nowhere else: the portal stages nothing for its own store */
  @Test
  void shouldStageNothingWhenTheSaveFails() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    when(request.getParameter("settings")).thenReturn(SETTINGS);
    doThrow(new IllegalStateException("Cannot write the setting")).when(hiddenApplicationService)
                                                                    .setHideAllowed(eq(TYPE), eq(NAME), eq(true), any());

    assertThrows(IllegalStateException.class, () -> portlet.processAction(request, response));

    verify(preferences, never()).setValue(any(), any());
    verify(preferences, never()).store();
    verifyNoInteractions(layoutService);
    verifyNoHidingWriteOutsideTheSave();
  }

  /** Turned off, the service clears every user's choice, so the block is back for everyone */
  @Test
  void shouldTurnTheHidingOffByTheWindowName() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    when(request.getParameter("settings")).thenReturn("{\"allowHiding\": false}");
    runTheWindowWrite(false);

    portlet.processAction(request, response);

    verify(hiddenApplicationService).setHideAllowed(eq(TYPE), eq(NAME), eq(false), any());
    verifyTheWindowSaved("{\"allowHiding\": false}");
  }

  /** A new window, a copy or a shared-layout window takes the option its settings carry, at its first display */
  @Test
  void shouldTakeTheHidingOfItsSettingsAtItsFirstDisplay() {
    when(preferences.getValue("settings", null)).thenReturn("{\"allowHiding\": false}", "{\"allowHiding\": true}");

    portlet.postSettingInit(preferences, NAME);
    verifyNoInteractions(hiddenApplicationService);

    portlet.postSettingInit(preferences, NAME);
    verify(hiddenApplicationService).setHideAllowed(TYPE, NAME, true);
  }

  /** A copy's option is imported once its name is recorded, never before */
  @Test
  void shouldNotSeedAWindowThatHasAStorageIdBeforeItsNameIsRecorded() {
    lenient().when(preferences.getValue("settings", null)).thenReturn(SETTINGS);

    portlet.preSettingInit(preferences, NAME);
    verifyNoInteractions(hiddenApplicationService);
  }

  /** A window configured in a shared layout is never saved: its option is seeded before its name is recorded */
  @Test
  void shouldSeedTheConfiguredHidingOfASharedLayoutWindowBeforeItsNameIsRecorded() {
    when(window.getStorageId()).thenReturn("");
    when(preferences.getValue("settings", null)).thenReturn(SETTINGS);

    portlet.preSettingInit(preferences, NAME);
    verify(hiddenApplicationService).setHideAllowed(TYPE, NAME, true);

    portlet.postSettingInit(preferences, NAME);
    verify(hiddenApplicationService).setHideAllowed(TYPE, NAME, true);
  }

  /** The seed writes only an option that is absent and configured on: a turn off is the editors', never a render's */
  @Test
  void shouldSeedNothingWhenTheOptionIsThereOrConfiguredOff() {
    when(window.getStorageId()).thenReturn("");
    when(preferences.getValue("settings", null)).thenReturn(SETTINGS, "{\"allowHiding\": false}");
    when(hiddenApplicationService.isHideAllowed(TYPE, NAME)).thenReturn(true);

    portlet.preSettingInit(preferences, NAME);
    portlet.preSettingInit(preferences, NAME);
    verify(hiddenApplicationService, never()).setHideAllowed(any(), any(), anyBoolean());
  }

  /** A failed seed fails the render before the name is recorded, so the next render seeds again */
  @Test
  void shouldFailTheRenderWhenTheSeedFails() {
    when(window.getStorageId()).thenReturn("");
    when(preferences.getValue("settings", null)).thenReturn(SETTINGS);
    doThrow(new IllegalStateException("Cannot write the setting")).when(hiddenApplicationService).setHideAllowed(TYPE, NAME, true);

    assertThrows(IllegalStateException.class, () -> portlet.preSettingInit(preferences, NAME));
  }

  /** A window configured in a shared layout offers no drawer: its preferences are never saved */
  @Test
  void shouldRefuseTheSaveOfAWindowConfiguredInASharedLayout() throws Exception {
    lenient().when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    lenient().when(request.getParameter("settings")).thenReturn(SETTINGS);
    when(window.getStorageId()).thenReturn("");

    assertThrows(PortletException.class, () -> portlet.processAction(request, response));
    verify(preferences, never()).store();
    verifyNoInteractions(hiddenApplicationService);
  }

  /** The option kept by name wins over the one the settings still carry, as the drawer and the page show it */
  @Test
  void shouldShowTheHidingKeptByTheWindowName() {
    when(preferences.getValue("settings", null)).thenReturn("{\"allowHiding\": true}", "{\"allowHiding\": false}");
    when(hiddenApplicationService.isHideAllowed(TYPE, NAME)).thenReturn(false, true);

    assertFalse(WelcomeMessagePortlet.getWindowSettings(preferences).getAllowHiding());
    assertTrue(WelcomeMessagePortlet.getWindowSettings(preferences).getAllowHiding());
  }

  /** A name written by hand may record a block the viewer cannot see: the page tells its option to its viewers only */
  @Test
  void shouldTellTheHidingKeptByNameToAViewerOfTheBlockOnly() {
    when(preferences.getValue("settings", null)).thenReturn("{\"allowHiding\": false}");
    when(hiddenApplicationService.isHideAllowed(TYPE, NAME)).thenReturn(true);
    when(hiddenApplicationService.canView(TYPE, NAME, "mary")).thenReturn(true);

    assertTrue(WelcomeMessagePortlet.getWindowSettings(preferences, "mary").getAllowHiding());
    assertFalse(WelcomeMessagePortlet.getWindowSettings(preferences, "john").getAllowHiding());
    assertFalse(WelcomeMessagePortlet.getWindowSettings(preferences, null).getAllowHiding());
  }

  @Test
  void shouldAnswerTheStoredSettings() throws Exception {
    String settings = "{\"desktop\": {\"subtitle\": {\"en\": \"\u00e9t\u00e9 \uD83D\uDC4B\"}}}";
    ByteArrayOutputStream answer = new ByteArrayOutputStream();
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    when(resourceRequest.getPreferences()).thenReturn(preferences);
    when(resourceResponse.getPortletOutputStream()).thenReturn(answer);
    when(preferences.getValue("settings", null)).thenReturn(settings);

    portlet.serveResource(resourceRequest, resourceResponse);

    assertEquals("{\"settings\":" + JsonUtils.toJsonString(WelcomeMessageSettings.parse(settings)) + "}",
                 answer.toString(StandardCharsets.UTF_8));
    assertTrue(answer.toString(StandardCharsets.UTF_8).contains("\u00e9t\u00e9 \uD83D\uDC4B"));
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
  void shouldRefuseAUserWhoCannotEditTheWindow() throws Exception {
    lenient().when(request.getParameter("settings")).thenReturn(SETTINGS);

    assertThrows(PortletException.class, () -> portlet.processAction(request, response));
    ConversationState.setCurrent(null);
    assertThrows(PortletException.class, () -> portlet.processAction(request, response));
    verify(preferences, never()).store();
    verifyNoInteractions(hiddenApplicationService);
  }

  @Test
  void shouldRefuseSettingsThatCannotBeRead() throws Exception {
    when(windowKindService.canEditSettings(TYPE, NAME, "mary")).thenReturn(true);
    when(request.getParameter("settings")).thenReturn(null, "{not json");

    assertThrows(PortletException.class, () -> portlet.processAction(request, response));
    assertThrows(PortletException.class, () -> portlet.processAction(request, response));
    verify(preferences, never()).store();
    verifyNoInteractions(hiddenApplicationService);
  }

  @Test
  void shouldShowTheDefaultMessageWhenTheStoredSettingsCannotBeRead() {
    when(preferences.getValue("settings", null)).thenReturn("{not json");
    assertEquals(WelcomeMessageSettings.parse(null), WelcomeMessagePortlet.getSettings(preferences));
  }

}
