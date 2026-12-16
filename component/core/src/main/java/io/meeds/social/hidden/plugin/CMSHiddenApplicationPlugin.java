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
package io.meeds.social.hidden.plugin;

import java.util.Locale;
import java.util.ResourceBundle;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;

import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.services.security.Identity;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.hidden.model.HiddenApplication;
import io.meeds.social.hidden.service.HiddenApplicationService;

/**
 * Lets each user hide a window whose editor allowed it, for a portlet whose
 * windows have a CMS setting of the application's type
 */
public abstract class CMSHiddenApplicationPlugin implements HiddenApplicationPlugin {

  @Autowired
  private CMSService               cmsService;

  @Autowired
  @Lazy
  private HiddenApplicationService hiddenApplicationService;

  @Autowired
  private ResourceBundleService    resourceBundleService;

  protected abstract String getBundleName();

  protected abstract String getTitleKey();

  @Override
  public HiddenApplication getApplication(String name, String language) {
    CMSSetting setting = cmsService.getSetting(getApplicationType(), name);
    return setting == null ? null :
                           new HiddenApplication(getApplicationType(),
                                                 name,
                                                 getTitle(language),
                                                 setting.getPageReference(),
                                                 hiddenApplicationService.isHideAllowed(getApplicationType(), name));
  }

  @Override
  public boolean canView(String name, Identity identity) {
    return cmsService.hasAccessPermission(identity, getApplicationType(), name);
  }

  private String getTitle(String language) {
    Locale locale = StringUtils.isBlank(language) ? Locale.ENGLISH : Locale.forLanguageTag(language.replace('_', '-'));
    ResourceBundle bundle = resourceBundleService.getResourceBundle(getBundleName(), locale);
    return bundle != null && bundle.containsKey(getTitleKey()) ? bundle.getString(getTitleKey()) : null;
  }

}
