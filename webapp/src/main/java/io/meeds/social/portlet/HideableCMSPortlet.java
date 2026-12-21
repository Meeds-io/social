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

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Function;

import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;
import javax.portlet.ResourceRequest;
import javax.portlet.ResourceResponse;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;

import io.meeds.social.hidden.service.HiddenApplicationService;

/**
 * A portlet that each user can hide for themselves when its editor allows it.
 * The option is kept by the window's name, which a draft shares with its live
 * window, so that a change applies to users at once; the settings carry it to
 * a new window, a copy or a window of a shared layout, which takes it once, at
 * its first display.
 */
public abstract class HideableCMSPortlet extends CMSPortlet {

  /**
   * @param preferences window preferences
   * @return whether the stored settings let users hide the window
   */
  protected abstract boolean isHidingAllowedInSettings(PortletPreferences preferences);

  /**
   * @param type application type of the window
   * @param name setting name of the window
   * @return whether the window lets each user hide it
   */
  public static boolean isHidingAllowed(String type, String name) {
    return StringUtils.isNotBlank(name) && getHiddenApplicationService().isHideAllowed(type, name);
  }

  /**
   * Turning hiding off drops every user's choice, so the block is back for
   * everyone, also when hiding is turned on again later
   *
   * @param name setting name of the window
   * @param allowed whether the window lets each user hide it
   */
  protected void setHidingAllowed(String name, boolean allowed) {
    getHiddenApplicationService().setHideAllowed(contentType, name, allowed);
  }

  @Override
  protected void postSettingInit(PortletPreferences preferences, String name) {
    super.postSettingInit(preferences, name);
    if (isHidingAllowedInSettings(preferences)) {
      setHidingAllowed(name, true);
    }
  }

  @Override
  public void doView(RenderRequest request, RenderResponse response) throws PortletException, IOException {
    checkSettingName(request.getPreferences());
    super.doView(request, response);
  }

  @Override
  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    boolean hidden = isHidingAllowed(contentType, name)
                     && getHiddenApplicationService().isHidden(contentType, name, request.getRemoteUser());
    request.setAttribute("hidden", hidden);
  }

  /**
   * The right of the window's kind: the page-content right on a page, the site
   * edit right in a site layout, administrators in the shared layout; none
   * on a draft site, whose windows are edited with the layout tools
   */
  @Override
  protected boolean canEdit(String name, Identity userAclIdentity) {
    return !isDraftSite()
           && getWindowKindService().canEditSettings(contentType, name, userAclIdentity == null ? null : userAclIdentity.getUserId());
  }

  /** Names a new window for its kind, as a page window's name when it has no storage id */
  @Override
  protected String generateRandomId() {
    UIPortlet uiPortlet = UIPortlet.getCurrentUIPortlet();
    if (uiPortlet == null || StringUtils.isBlank(uiPortlet.getStorageId())) {
      return super.generateRandomId();
    }
    return generateKindSettingName(uiPortlet);
  }

  @Override
  protected String generateDuplicateName(String name) {
    String newName;
    do {
      newName = getWindowKindService().generateSettingNameLike(name);
    } while (isSettingNameExists(newName));
    return newName;
  }

  /** Records the setting in the context of the window's kind */
  @Override
  protected void saveSettingName(String name, String pageReference, long spaceId) {
    UIPortlet uiPortlet = UIPortlet.getCurrentUIPortlet();
    if (uiPortlet == null) {
      super.saveSettingName(name, pageReference, spaceId);
    } else {
      String settingPageReference = getKindPageReference(name, pageReference, uiPortlet);
      super.saveSettingName(name, settingPageReference, getWindowKindService().getContextSpaceId(name, settingPageReference));
    }
  }

  /**
   * Answers the window's settings to its editors only, never from a cache
   *
   * @param request resource request
   * @param response response to answer
   * @param json computes the settings to answer
   * @throws IOException when the content can't be written
   */
  protected void serveSettingsToEditor(ResourceRequest request,
                                       ResourceResponse response,
                                       Function<String, String> json) throws IOException {
    response.setProperty("Cache-Control", "private, no-store");
    String name = request.getPreferences().getValue(NAME, null);
    ConversationState conversationState = ConversationState.getCurrent();
    Identity identity = conversationState == null ? null : conversationState.getIdentity();
    if (StringUtils.isBlank(name) || identity == null || !canEdit(name, identity)) {
      response.setProperty(ResourceResponse.HTTP_STATUS_CODE, "403");
      return;
    }
    writeJson(response, json.apply(name));
  }

  /**
   * @param response response to a resource request
   * @param json content to answer
   * @throws IOException when the content can't be written
   */
  protected void writeJson(ResourceResponse response, String json) throws IOException {
    response.setContentType("application/json");
    // The portal's writer replaces each half of an emoji by a square
    try (OutputStream outputStream = response.getPortletOutputStream()) {
      outputStream.write(json.getBytes(StandardCharsets.UTF_8));
    }
  }

  private static HiddenApplicationService getHiddenApplicationService() {
    return CommonsUtils.getService(HiddenApplicationService.class);
  }

}
