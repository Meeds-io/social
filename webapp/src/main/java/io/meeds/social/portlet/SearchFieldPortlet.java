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
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.search.SearchService;
import org.exoplatform.social.core.space.spi.SpaceService;

import io.meeds.social.portlet.model.SearchFieldStoredSettings;
import io.meeds.social.search.model.SearchFieldSettings;
import io.meeds.social.search.plugin.SearchFieldHiddenApplicationPlugin;
import io.meeds.social.search.model.SearchFieldSpace;
import io.meeds.social.util.JsonUtils;
import io.meeds.social.util.SettingsTranslationUtils;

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
    // An editor of the block, or a viewer of it, gets the option it keeps by name; any other reader the window's own key
    if (StringUtils.isNotBlank(name)
        && (canEdit || canViewBlock(SearchFieldHiddenApplicationPlugin.APPLICATION_TYPE, name, username))) {
      settings.setAllowHiding(isHidingAllowed(SearchFieldHiddenApplicationPlugin.APPLICATION_TYPE, name));
    }
    SpaceService spaceService = CommonsUtils.getService(SpaceService.class);
    List<SearchFieldSpace> spaces = SearchFieldSpace.getMemberSpaces(settings.getSpaceIds(), spaceService, username);
    List<Long> otherSpaceIds = SearchFieldSpace.getOtherSpaceIds(settings.getSpaceIds(), spaceService, username);
    boolean limitedToSpaces = !spaces.isEmpty() || !otherSpaceIds.isEmpty();
    int otherSpaces = canEdit ? otherSpaceIds.size() : 0;
    settings.setSpaceIds(spaces.stream().map(space -> Long.valueOf(space.id())).toList());
    return JsonUtils.toJsonString(new SearchFieldStoredSettings(name, settings, spaces, limitedToSpaces, otherSpaces));
  }

  /**
   * @param preferences window preferences
   * @param username current user, null for a visitor
   * @param canEdit whether the user can edit the settings
   * @return false when the field searches only spaces that exist and the user
   *         is a member of none of them, unless the user can edit it
   */
  public static boolean isShownTo(PortletPreferences preferences, String username, boolean canEdit) {
    List<Long> spaceIds = getSettings(preferences).getSpaceIds();
    if (canEdit || spaceIds.isEmpty()) {
      return true;
    }
    SpaceService spaceService = CommonsUtils.getService(SpaceService.class);
    return !SearchFieldSpace.getMemberSpaceIds(spaceIds, spaceService, username).isEmpty()
           || SearchFieldSpace.getOtherSpaceIds(spaceIds, spaceService, username).isEmpty();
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
    SearchFieldSettings stored = getSettings(preferences);
    LocaleConfigService localeConfigService = CommonsUtils.getService(LocaleConfigService.class);
    SearchFieldSettings settings;
    try {
      settings = SearchFieldSettings.parseSubmitted(value,
                                                    stored,
                                                    getEnabledContentTypes(identity.getUserId()),
                                                    SettingsTranslationUtils.getPlatformLanguages(localeConfigService),
                                                    SettingsTranslationUtils.getDefaultLanguage(localeConfigService));
    } catch (IllegalArgumentException e) {
      throw new PortletException("Settings refused", e);
    }
    SpaceService spaceService = CommonsUtils.getService(SpaceService.class);
    if (!SearchFieldSpace.getMemberSpaceIds(settings.getSpaceIds(), spaceService, identity.getUserId())
                         .containsAll(settings.getSpaceIds())) {
      throw new PortletException("Settings refused: a chosen space doesn't exist or the editor isn't a member of it");
    }
    if (!REMOVE.equals(request.getParameter(OTHER_SPACES))) {
      List<Long> storedSpaceIds = stored.getSpaceIds();
      try {
        settings.keepOtherSpaces(storedSpaceIds,
                                 SearchFieldSpace.getMemberSpaceIds(storedSpaceIds, spaceService, identity.getUserId()),
                                 SearchFieldSpace.getOtherSpaceIds(storedSpaceIds, spaceService, identity.getUserId()));
      } catch (IllegalArgumentException e) {
        throw new PortletException("Settings refused", e);
      }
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
                          name -> getSettingsJson(request.getPreferences(), name, request.getRemoteUser(), true));
  }

  @Override
  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    super.setViewRequestAttributes(name, request, response);
    // A draft site is opened by its editors alone, and its windows grant no settings right
    request.setAttribute("shown",
                         isDraftSite()
                             || isShownTo(request.getPreferences(),
                                          request.getRemoteUser(),
                                          Boolean.TRUE.equals(request.getAttribute("canEdit"))));
    request.setAttribute("connectors",
                         JsonUtils.toJsonString(CommonsUtils.getService(SearchService.class).getEnabledConnectors(request.getRemoteUser())));
  }

  private static Set<String> getEnabledContentTypes(String username) {
    return CommonsUtils.getService(SearchService.class)
                       .getEnabledConnectors(username)
                       .stream()
                       .map(connector -> connector.getName())
                       .collect(Collectors.toSet());
  }

  @Override
  protected boolean isHidingAllowedInSettings(PortletPreferences preferences) {
    return getSettings(preferences).getAllowHiding();
  }

}
