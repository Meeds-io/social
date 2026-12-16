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
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.social.hidden.service.HiddenApplicationService;
import io.meeds.social.portlet.model.WelcomeMessageStoredSettings;
import io.meeds.social.util.JsonUtils;
import io.meeds.social.welcome.model.WelcomeMessageSettings;
import io.meeds.social.welcome.plugin.WelcomeMessageHiddenApplicationPlugin;

/**
 * Greets the current user with their avatar, a short text and their first
 * name
 */
public class WelcomeMessagePortlet extends CMSPortlet {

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
      settings = WelcomeMessageSettings.parse(value);
    } catch (IllegalArgumentException e) {
      throw new PortletException("Settings refused", e);
    }
    if (!settings.getAllowHiding().equals(getSettings(preferences).getAllowHiding())) {
      // A draft shares its name with the live window, whose users' choices must stay until the publication
      name = duplicateSetting(name);
      getHiddenApplicationService().setHideAllowed(APPLICATION_TYPE, name, settings.getAllowHiding());
      preferences.setValue(NAME, name);
    }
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
    response.setContentType("application/json");
    PortletPreferences preferences = request.getPreferences();
    response.getWriter()
            .write(JsonUtils.toJsonString(new WelcomeMessageStoredSettings(preferences.getValue(NAME, null),
                                                                          getSettings(preferences))));
  }

  @Override
  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    String username = request.getRemoteUser();
    HiddenApplicationService hiddenApplicationService = getHiddenApplicationService();
    boolean allowHiding = hiddenApplicationService.isHideAllowed(APPLICATION_TYPE, name);
    request.setAttribute("hidden", allowHiding && hiddenApplicationService.isHidden(APPLICATION_TYPE, name, username));
    if (StringUtils.isNotBlank(username)) {
      Profile profile = CommonsUtils.getService(IdentityManager.class).getOrCreateUserIdentity(username).getProfile();
      request.setAttribute("firstName", profile.getProperty(Profile.FIRST_NAME));
      request.setAttribute("fullName", profile.getFullName());
      request.setAttribute("avatarUrl", profile.getAvatarUrl());
    }
  }

  /**
   * Records whether users can hide a window when its setting is created: a
   * copied window brings its settings, not this record
   */
  @Override
  protected void postSettingInit(PortletPreferences preferences, String name) {
    getHiddenApplicationService().setHideAllowed(APPLICATION_TYPE, name, getSettings(preferences).getAllowHiding());
  }

  private HiddenApplicationService getHiddenApplicationService() {
    return CommonsUtils.getService(HiddenApplicationService.class);
  }

}
