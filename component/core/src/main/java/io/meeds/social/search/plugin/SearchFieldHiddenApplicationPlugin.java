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
package io.meeds.social.search.plugin;

import org.springframework.stereotype.Service;

import io.meeds.social.hidden.plugin.CMSHiddenApplicationPlugin;
import io.meeds.social.search.model.SearchFieldSettings;

/**
 * Lets each user hide a Search field window whose editor allowed it
 */
@Service("searchFieldHiddenApplicationPlugin")
public class SearchFieldHiddenApplicationPlugin extends CMSHiddenApplicationPlugin {

  /** Application type, and the type of the window's CMS setting */
  public static final String APPLICATION_TYPE = "searchField";

  public static final String BUNDLE_NAME      = "locale.portlet.SearchField";

  public static final String TITLE_KEY        = "searchField.title";

  @Override
  public String getApplicationType() {
    return APPLICATION_TYPE;
  }

  @Override
  protected String getBundleName() {
    return BUNDLE_NAME;
  }

  @Override
  protected String getTitleKey() {
    return TITLE_KEY;
  }

  @Override
  protected boolean isHidingAllowed(String settings) {
    try {
      return SearchFieldSettings.parse(settings).getAllowHiding();
    } catch (IllegalArgumentException _) {
      return false;
    }
  }

}
