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

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.exoplatform.commons.search.index.IndexingService;
import org.exoplatform.commons.upgrade.UpgradePluginExecutionContext;
import org.exoplatform.commons.upgrade.UpgradeProductPlugin;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.jpa.search.ProfileIndexingServiceConnector;
import org.exoplatform.social.core.jpa.storage.dao.IdentityDAO;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;

/**
 * Reindexes the profile of every enabled user who hid one of the named
 * properties, so that the index follows their choice.
 */
public class HiddenPositionReindexUpgradePlugin extends UpgradeProductPlugin {

  private static final Log             LOG                 = ExoLogger.getExoLogger(HiddenPositionReindexUpgradePlugin.class);

  private static final int             IDENTITY_BATCH_SIZE = 250;

  private final ProfilePropertyService profilePropertyService;

  private final IdentityDAO            identityDAO;

  private final IdentityManager        identityManager;

  private final IndexingService        indexingService;

  public HiddenPositionReindexUpgradePlugin(InitParams initParams,
                                            ProfilePropertyService profilePropertyService,
                                            IdentityDAO identityDAO,
                                            IdentityManager identityManager,
                                            IndexingService indexingService) {
    super(initParams);
    this.profilePropertyService = profilePropertyService;
    this.identityDAO = identityDAO;
    this.identityManager = identityManager;
    this.indexingService = indexingService;
  }

  @Override
  public boolean shouldProceedToUpgrade(String newVersion,
                                        String previousGroupVersion,
                                        UpgradePluginExecutionContext previousUpgradePluginExecution) {
    int executionCount = previousUpgradePluginExecution == null ? 0 : previousUpgradePluginExecution.getExecutionCount();
    return !isExecuteOnlyOnce() || executionCount == 0;
  }

  @Override
  public void processUpgrade(String oldVersion, String newVersion) {
    Set<Long> settingIds = getReindexedSettingIds();
    Set<String> propertyNames = getReindexedPropertyNames();
    if (settingIds.isEmpty() && propertyNames.isEmpty()) {
      LOG.info("{}: no such profile property, no profile to reindex", getName());
      return;
    }
    long startTime = System.currentTimeMillis();
    LOG.info("Start Upgrade:: {}, reindex the profiles of the users who hid one of the properties {} or hold one of {}",
             getName(),
             settingIds,
             propertyNames);
    int reindexedCount = 0;
    try {
      Set<Long> holderIds = readHolderIds(propertyNames);
      List<Long> identityIds = identityDAO.getIdsByProviderAfterId(OrganizationIdentityProvider.NAME, 0, IDENTITY_BATCH_SIZE);
      while (!identityIds.isEmpty()) {
        for (Long identityId : identityIds) {
          if ((holderIds.contains(identityId)
              || profilePropertyService.getHiddenProfilePropertyIds(identityId).stream().anyMatch(settingIds::contains))
              && isIndexed(identityId)) {
            indexingService.reindex(ProfileIndexingServiceConnector.TYPE, String.valueOf(identityId));
            reindexedCount++;
          }
        }
        identityIds = identityDAO.getIdsByProviderAfterId(OrganizationIdentityProvider.NAME,
                                                          identityIds.getLast(),
                                                          IDENTITY_BATCH_SIZE);
      }
    } catch (Exception e) {
      throw new IllegalStateException("Error reindexing the profiles of the users who hid a property, the upgrade will be re-attempted on next startup",
                                      e);
    }
    LOG.info("End Upgrade:: {}, {} profiles queued for reindexing. It took {} ms",
             getName(),
             reindexedCount,
             System.currentTimeMillis() - startTime);
  }

  /**
   * @return the ids of the property settings whose hiding by a user makes that
   *         user's profile one to reindex, empty when there is none
   */
  protected Set<Long> getReindexedSettingIds() {
    ProfilePropertySetting positionSetting = profilePropertyService.getProfileSettingByName(Profile.POSITION);
    return positionSetting == null ? Set.of() : Set.of(positionSetting.getId());
  }

  /**
   * @return the names of the profile properties whose holders' profiles are to
   *         reindex, whatever they hid, empty when there is none
   */
  protected Set<String> getReindexedPropertyNames() {
    return Set.of();
  }

  private Set<Long> readHolderIds(Set<String> propertyNames) {
    Set<Long> holderIds = new HashSet<>();
    for (String propertyName : propertyNames) {
      List<Long> identityIds = identityDAO.getIdsHoldingPropertyAfterId(OrganizationIdentityProvider.NAME,
                                                                        propertyName,
                                                                        0,
                                                                        IDENTITY_BATCH_SIZE);
      while (!identityIds.isEmpty()) {
        holderIds.addAll(identityIds);
        identityIds = identityDAO.getIdsHoldingPropertyAfterId(OrganizationIdentityProvider.NAME,
                                                               propertyName,
                                                               identityIds.getLast(),
                                                               IDENTITY_BATCH_SIZE);
      }
    }
    return holderIds;
  }

  /**
   * A disabled user's profile is removed from the index, and a deleted user's
   * never returns to it: reindexing either would put it back
   */
  private boolean isIndexed(long identityId) {
    Identity identity = identityManager.getIdentity(identityId);
    return identity != null && identity.isEnable() && !identity.isDeleted();
  }

}
