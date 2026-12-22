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

import java.io.IOException;

import javax.portlet.ActionRequest;
import javax.portlet.ActionResponse;
import javax.portlet.PortletConfig;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;
import javax.portlet.ResourceRequest;
import javax.portlet.ResourceResponse;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.social.portlet.model.WelcomeMessageStoredSettings;
import io.meeds.social.util.JsonUtils;
import io.meeds.social.util.SettingsTranslationUtils;
import io.meeds.social.welcome.model.WelcomeMessageSettings;
import io.meeds.social.welcome.plugin.WelcomeMessageHiddenApplicationPlugin;

/**
 * Greets the current user with their avatar, a short text and their first
 * name
 */
public class WelcomeMessagePortlet extends HideableCMSPortlet {

  public static final String  SETTINGS_PREFERENCE = "settings";

  private static final String APPLICATION_TYPE    = WelcomeMessageHiddenApplicationPlugin.APPLICATION_TYPE;

  private static final Log    LOG                 = ExoLogger.getLogger(WelcomeMessagePortlet.class);

  /**
   * @param preferences window preferences
   * @return the stored settings, the default ones when they can't be read: an
   *         imported preference never blocks the page
   */
  public static WelcomeMessageSettings getSettings(PortletPreferences preferences) {
    try {
      return WelcomeMessageSettings.parse(preferences.getValue(SETTINGS_PREFERENCE, null));
    } catch (IllegalArgumentException e) {
      LOG.warn("Unreadable settings of a Welcome Message window, the default ones are used", e);
      return WelcomeMessageSettings.parse(null);
    }
  }

  /**
   * @param preferences window preferences
   * @return the stored settings, with the Allow hiding the window keeps by name,
   *         for an editor of the block
   */
  public static WelcomeMessageSettings getWindowSettings(PortletPreferences preferences) {
    return getWindowSettings(preferences, null, true);
  }

  /**
   * @param preferences window preferences
   * @param username current user, null for a visitor
   * @return the stored settings, with the Allow hiding the window keeps by name
   *         to a viewer of the block the name records, its own key to any other
   */
  public static WelcomeMessageSettings getWindowSettings(PortletPreferences preferences, String username) {
    return getWindowSettings(preferences, username, false);
  }

  private static WelcomeMessageSettings getWindowSettings(PortletPreferences preferences, String username, boolean editor) {
    WelcomeMessageSettings settings = getSettings(preferences);
    String name = preferences.getValue(NAME, null);
    if (StringUtils.isNotBlank(name) && (editor || canViewBlock(APPLICATION_TYPE, name, username))) {
      settings.setAllowHiding(isHidingAllowed(APPLICATION_TYPE, name));
    }
    return settings;
  }

  @Override
  public void init(PortletConfig config) throws PortletException {
    super.init(config);
    this.contentType = APPLICATION_TYPE;
  }

  @Override
  public void processAction(ActionRequest request, ActionResponse response) throws PortletException, IOException {
    PortletPreferences preferences = request.getPreferences();
    String name = preferences.getValue(NAME, null);
    ConversationState conversationState = ConversationState.getCurrent();
    Identity identity = conversationState == null ? null : conversationState.getIdentity();
    if (StringUtils.isBlank(name) || identity == null || !canEdit(name, identity)) {
      throw new PortletException("User is not allowed to edit settings");
    }
    String value = request.getParameter(SETTINGS_PREFERENCE);
    if (StringUtils.isBlank(value)) {
      throw new PortletException("Settings are mandatory");
    }
    WelcomeMessageSettings settings;
    try {
      LocaleConfigService localeConfigService = CommonsUtils.getService(LocaleConfigService.class);
      settings = WelcomeMessageSettings.parseSubmitted(value,
                                                       getSettings(preferences),
                                                       SettingsTranslationUtils.getPlatformLanguages(localeConfigService),
                                                       SettingsTranslationUtils.getDefaultLanguage(localeConfigService));
    } catch (IllegalArgumentException e) {
      throw new PortletException("Settings refused", e);
    }
    // Written before store(): portal saves the staged preferences even when the action fails
    setHidingAllowed(name, settings.getAllowHiding());
    preferences.setValue(SETTINGS_PREFERENCE, JsonUtils.toJsonString(settings));
    preferences.store();
  }

  /**
   * Answers the stored settings, which tell the drawer whether its save was
   * applied, the portal answering a refused action with a 200, and the name,
   * which a save can change
   */
  @Override
  public void serveResource(ResourceRequest request, ResourceResponse response) throws PortletException, IOException {
    serveSettingsToEditor(request,
                          response,
                          name -> JsonUtils.toJsonString(new WelcomeMessageStoredSettings(name,
                                                                                          getWindowSettings(request.getPreferences()))));
  }

  @Override
  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    super.setViewRequestAttributes(name, request, response);
    String username = request.getRemoteUser();
    if (StringUtils.isNotBlank(username)) {
      Profile profile = CommonsUtils.getService(IdentityManager.class).getOrCreateUserIdentity(username).getProfile();
      request.setAttribute("firstName", profile.getProperty(Profile.FIRST_NAME));
      request.setAttribute("fullName", profile.getFullName());
      request.setAttribute("avatarUrl", profile.getAvatarUrl());
    }
  }

  @Override
  protected boolean isHidingAllowedInSettings(PortletPreferences preferences) {
    return getSettings(preferences).getAllowHiding();
  }

}
