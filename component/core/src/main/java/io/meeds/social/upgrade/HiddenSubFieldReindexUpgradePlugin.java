/*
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
package io.meeds.social.upgrade;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.exoplatform.commons.search.index.IndexingService;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.social.core.jpa.storage.dao.IdentityDAO;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;

/**
 * Reindexes the profile of every enabled user who hid a sub-field of a profile
 * property, such as one of their phones, or a property that has sub-fields, and
 * of every enabled user who holds a sub-field that isn't visible or its parent,
 * so that the profile index holds the values of the sub-fields that are shown.
 */
public class HiddenSubFieldReindexUpgradePlugin extends HiddenPositionReindexUpgradePlugin {

  private final ProfilePropertyService profilePropertyService;

  public HiddenSubFieldReindexUpgradePlugin(InitParams initParams,
                                            ProfilePropertyService profilePropertyService,
                                            IdentityDAO identityDAO,
                                            IdentityManager identityManager,
                                            IndexingService indexingService) {
    super(initParams, profilePropertyService, identityDAO, identityManager, indexingService);
    this.profilePropertyService = profilePropertyService;
  }

  @Override
  protected Set<Long> getReindexedSettingIds() {
    return profilePropertyService.getPropertySettings()
                                 .stream()
                                 .filter(setting -> setting.getParentId() != null && setting.getParentId() > 0)
                                 .flatMap(setting -> Stream.of(setting.getId(), setting.getParentId()))
                                 .collect(Collectors.toSet());
  }

  /**
   * The sub-fields that aren't visible, or whose parent isn't, with their
   * parent, which may hold their values.
   */
  @Override
  protected Set<String> getReindexedPropertyNames() {
    Map<Long, ProfilePropertySetting> settings = profilePropertyService.getPropertySettings()
                                                                       .stream()
                                                                       .collect(Collectors.toMap(ProfilePropertySetting::getId,
                                                                                                 Function.identity()));
    return settings.values()
                   .stream()
                   .filter(setting -> setting.getParentId() != null && settings.containsKey(setting.getParentId()))
                   .filter(setting -> !setting.isVisible() || !settings.get(setting.getParentId()).isVisible())
                   .flatMap(setting -> Stream.of(setting.getPropertyName(),
                                                 settings.get(setting.getParentId()).getPropertyName()))
                   .collect(Collectors.toSet());
  }

}
