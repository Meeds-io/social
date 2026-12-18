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
import java.util.ArrayList;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.List;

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

import io.meeds.social.portlet.model.SearchFieldStoredSettings;
import io.meeds.social.search.model.SearchFieldSettings;
import io.meeds.social.search.model.SearchFieldSpace;
import io.meeds.social.util.JsonUtils;

/**
 * A search field that opens the platform's search drawer, limited in advance
 * to some spaces and content types
 */
public class SearchFieldPortlet extends HideableCMSPortlet {

  public static final String SETTINGS_PREFERENCE = "settings";

  /** Posted with {@link #REMOVE} to drop the selected spaces the editor can't see */
  public static final String OTHER_SPACES        = "other_spaces";

  public static final String REMOVE              = "remove";

  private static final Log   LOG                 = ExoLogger.getLogger(SearchFieldPortlet.class);

  /**
   * @param preferences window preferences
   * @param name setting name of the window
   * @param username current user, null for a visitor
   * @param canEdit whether the user can edit the settings, who alone is told
   *          how many selected spaces they can't see
   * @return JSON of the name and of the settings, holding only the selected
   *         spaces the user is a member of
   */
  public static String getSettingsJson(PortletPreferences preferences, String name, String username, boolean canEdit) {
    SearchFieldSettings settings = getSettings(preferences);
    List<SearchFieldSpace> spaces = SearchFieldSpace.getMemberSpaces(settings.getSpaceIds(),
                                                                     CommonsUtils.getService(SpaceService.class),
                                                                     username);
    boolean limitedToSpaces = !settings.getSpaceIds().isEmpty();
    int otherSpaces = canEdit ? settings.getSpaceIds().size() - spaces.size() : 0;
    settings.setSpaceIds(spaces.stream().map(space -> Long.valueOf(space.id())).toList());
    return JsonUtils.toJsonString(new SearchFieldStoredSettings(name, settings, spaces, limitedToSpaces, otherSpaces));
  }

  /**
   * @param preferences window preferences
   * @return the stored settings, the default ones when they can't be read: an
   *         imported preference never blocks the page
   */
  private static SearchFieldSettings getSettings(PortletPreferences preferences) {
    try {
      return SearchFieldSettings.parse(preferences.getValue(SETTINGS_PREFERENCE, null));
    } catch (IllegalArgumentException e) {
      LOG.warn("Unreadable settings of a Search field window, the default ones are used", e);
      return SearchFieldSettings.parse(null);
    }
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
    SearchFieldSettings settings;
    try {
      settings = SearchFieldSettings.parseSubmitted(value);
    } catch (IllegalArgumentException e) {
      throw new PortletException("Settings refused", e);
    }
    if (!REMOVE.equals(request.getParameter(OTHER_SPACES))) {
      keepOtherSpaces(settings, getSettings(preferences).getSpaceIds(), identity.getUserId());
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
    response.setProperty("Cache-Control", "private, no-store");
    PortletPreferences preferences = request.getPreferences();
    String name = preferences.getValue(NAME, null);
    ConversationState conversationState = ConversationState.getCurrent();
    Identity identity = conversationState == null ? null : conversationState.getIdentity();
    if (StringUtils.isBlank(name) || identity == null || !canEdit(name, identity)) {
      response.setProperty(ResourceResponse.HTTP_STATUS_CODE, "403");
      return;
    }
    writeJson(response, getSettingsJson(preferences, name, request.getRemoteUser(), true));
  }

  @Override
  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    super.setViewRequestAttributes(name, request, response);
    request.setAttribute("connectors",
                         JsonUtils.toJsonString(CommonsUtils.getService(SearchService.class).getEnabledConnectors(request.getRemoteUser())));
  }

  /**
   * The editor sees only the selected spaces they are a member of: the others
   * stay selected unless the editor removed them
   */
  private static void keepOtherSpaces(SearchFieldSettings settings,
                                      List<Long> storedSpaceIds,
                                      String username) throws PortletException {
    Set<Long> memberSpaceIds = SearchFieldSpace.getMemberSpaces(storedSpaceIds,
                                                                CommonsUtils.getService(SpaceService.class),
                                                                username)
                                               .stream()
                                               .map(space -> Long.valueOf(space.id()))
                                               .collect(Collectors.toSet());
    List<Long> spaceIds = new ArrayList<>(settings.getSpaceIds());
    storedSpaceIds.stream()
                  .filter(id -> !memberSpaceIds.contains(id) && !spaceIds.contains(id))
                  .forEach(spaceIds::add);
    if (spaceIds.size() > SearchFieldSettings.MAX_FILTER_VALUES) {
      throw new PortletException("Settings refused: too many spaces");
    }
    settings.setSpaceIds(spaceIds);
  }

  @Override
  protected boolean isHidingAllowed(PortletPreferences preferences) {
    return getSettings(preferences).getAllowHiding();
  }

}
