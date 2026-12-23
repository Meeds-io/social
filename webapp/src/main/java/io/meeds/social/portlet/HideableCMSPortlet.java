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

import javax.portlet.PortletPreferences;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;
import javax.portlet.ResourceRequest;
import javax.portlet.ResourceResponse;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.portal.config.model.PersistentApplicationState;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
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
   * A name written by hand may record a block the viewer cannot see: its option
   * is told to that block's viewers only, as Hidden content decides
   *
   * @param type application type
   * @param name setting name of the window
   * @param username current user, null for a visitor
   * @return whether the user can view the block the name records
   */
  public static boolean canViewBlock(String type, String name, String username) {
    return StringUtils.isNotBlank(name) && getHiddenApplicationService().canView(type, name, username);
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

  /**
   * Saves Allow hiding and one preference of the window in one transaction,
   * the window written through the portal's layout service on the action's
   * thread: the portal's store after the action would commit on its own. The
   * caller has checked the edit right, which requires a storage id.
   *
   * @param name setting name of the window
   * @param allowed whether the window lets each user hide it
   * @param preferenceName the preference that holds the window's settings
   * @param value the settings to store
   */
  protected void saveSettings(String name, boolean allowed, String preferenceName, String value) {
    PersistentApplicationState state = new PersistentApplicationState(UIPortlet.getCurrentUIPortlet().getStorageId());
    getHiddenApplicationService().setHideAllowed(contentType, name, allowed, () -> {
      LayoutService layoutService = CommonsUtils.getService(LayoutService.class);
      // A window removed while the save runs is written to nowhere, without error: the option would commit alone
      if (layoutService.getApplicationModel(state.getStorageId()) == null) {
        throw new IllegalStateException(String.format("Window %s doesn't exist", state.getStorageId()));
      }
      Portlet preferences = layoutService.load(state);
      if (preferences == null) {
        preferences = new Portlet();
      }
      preferences.setValue(preferenceName, value);
      layoutService.save(state, preferences);
    });
  }

  /**
   * A window configured in a shared layout is never saved: its configured
   * option is seeded once, before its name is recorded, so that the render
   * after a failed seed makes it again
   */
  @Override
  protected void preSettingInit(PortletPreferences preferences, String name) {
    super.preSettingInit(preferences, name);
    if (!hasStorageId() && isHidingAllowedInSettings(preferences)
        && !getHiddenApplicationService().isHideAllowed(contentType, name)) {
      setHidingAllowed(name, true);
    }
  }

  /** Imports the option a copy carries in its settings */
  @Override
  protected void postSettingInit(PortletPreferences preferences, String name) {
    super.postSettingInit(preferences, name);
    if (hasStorageId() && isHidingAllowedInSettings(preferences)) {
      setHidingAllowed(name, true);
    }
  }

  @Override
  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    boolean allowHiding = isHidingAllowed(contentType, name) && canViewBlock(contentType, name, request.getRemoteUser());
    request.setAttribute("allowHiding", allowHiding);
    request.setAttribute("hidden", allowHiding && getHiddenApplicationService().isHidden(contentType, name, request.getRemoteUser()));
  }

  /**
   * The right of the window's kind: the page-content right on a page, the site
   * edit right in a site layout, administrators in the shared layout; none
   * on a draft site, whose windows are edited with the layout tools, nor for a
   * window configured in a shared layout, whose preferences are never saved
   */
  @Override
  protected boolean canEdit(String name, Identity userAclIdentity) {
    return !isDraftSite() && hasStorageId()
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

  private static boolean hasStorageId() {
    UIPortlet uiPortlet = UIPortlet.getCurrentUIPortlet();
    return uiPortlet != null && StringUtils.isNotBlank(uiPortlet.getStorageId());
  }

  private static HiddenApplicationService getHiddenApplicationService() {
    return CommonsUtils.getService(HiddenApplicationService.class);
  }

}
