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

import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.ReadOnlyException;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;
import javax.portlet.ResourceResponse;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.services.security.Identity;

import io.meeds.social.hidden.service.HiddenApplicationService;

/**
 * A portlet that each user can hide for themselves when its editor allows it
 * in its settings
 */
public abstract class HideableCMSPortlet extends CMSPortlet {

  /**
   * @param preferences window preferences
   * @return whether the stored settings let users hide the window
   */
  protected abstract boolean isHidingAllowed(PortletPreferences preferences);

  @Override
  public void doView(RenderRequest request, RenderResponse response) throws PortletException, IOException {
    checkSettingName(request.getPreferences());
    super.doView(request, response);
  }

  @Override
  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    HiddenApplicationService hiddenApplicationService = getHiddenApplicationService();
    boolean hidden = hiddenApplicationService.isHideAllowed(contentType, name)
                     && hiddenApplicationService.isHidden(contentType, name, request.getRemoteUser());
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
   * Records whether users can hide a window when its setting is created: a
   * copied window brings its settings, not this record
   */
  @Override
  protected void postSettingInit(PortletPreferences preferences, String name) {
    getHiddenApplicationService().setHideAllowed(contentType, name, isHidingAllowed(preferences));
  }

  /**
   * Records a change of whether users can hide the window. To call before the
   * new settings are set in the preferences, and before their store()
   *
   * @param preferences window preferences, still holding the stored settings
   * @param name setting name of the window
   * @param allowed whether the new settings let users hide the window
   * @throws ReadOnlyException when the preferences can't be changed
   */
  protected void saveHidingAllowed(PortletPreferences preferences, String name, boolean allowed) throws ReadOnlyException {
    if (allowed != isHidingAllowed(preferences)) {
      // A draft shares its name with the live window, whose users' choices must stay until the publication
      String newName = duplicateSetting(name);
      getHiddenApplicationService().setHideAllowed(contentType, newName, allowed);
      preferences.setValue(NAME, newName);
    }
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

  private HiddenApplicationService getHiddenApplicationService() {
    return CommonsUtils.getService(HiddenApplicationService.class);
  }

}
