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
import java.util.Map;

import javax.portlet.ActionRequest;
import javax.portlet.ActionResponse;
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
import org.exoplatform.social.core.search.SearchService;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.social.search.model.SearchFieldSettings;
import io.meeds.social.search.model.SearchFieldSpace;
import io.meeds.social.util.JsonUtils;

/**
 * A search field that opens the platform's search drawer, limited in advance
 * to some spaces and content types
 */
public class SearchFieldPortlet extends CMSPortlet {

  public static final String SETTINGS_PREFERENCE = "settings";

  private static final Log   LOG                 = ExoLogger.getLogger(SearchFieldPortlet.class);

  /**
   * @param preferences window preferences
   * @param username current user, null for a visitor
   * @return JSON of the settings with the selected spaces the user can see,
   *         the default settings when the stored ones can't be read: an
   *         imported preference never blocks the page
   */
  public static String getSettingsJson(PortletPreferences preferences, String username) {
    SearchFieldSettings settings;
    try {
      settings = SearchFieldSettings.parse(preferences.getValue(SETTINGS_PREFERENCE, null));
    } catch (IllegalArgumentException e) {
      LOG.warn("Unreadable settings of a Search field window, the default ones are used", e);
      settings = SearchFieldSettings.parse(null);
    }
    return JsonUtils.toJsonString(Map.of("settings",
                                         settings,
                                         "spaces",
                                         SearchFieldSpace.getMemberSpaces(settings.getSpaceIds(),
                                                                          CommonsUtils.getService(SpaceService.class),
                                                                          username)));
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
    try {
      preferences.setValue(SETTINGS_PREFERENCE, JsonUtils.toJsonString(SearchFieldSettings.parse(value)));
    } catch (IllegalArgumentException e) {
      throw new PortletException("Settings refused", e);
    }
    preferences.store();
  }

  /**
   * Answers the stored settings, which tell the drawer whether its save was
   * applied: the portal answers a refused action with a 200
   */
  @Override
  public void serveResource(ResourceRequest request, ResourceResponse response) throws PortletException, IOException {
    response.setContentType("application/json");
    response.getWriter().write(getSettingsJson(request.getPreferences(), request.getRemoteUser()));
  }

  @Override
  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    String username = request.getRemoteUser();
    request.setAttribute("settings", getSettingsJson(request.getPreferences(), username));
    request.setAttribute("connectors",
                         JsonUtils.toJsonString(CommonsUtils.getService(SearchService.class).getEnabledConnectors(username)));
  }

}
