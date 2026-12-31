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

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.search.index.IndexingService;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.jpa.search.ProfileIndexingServiceConnector;
import org.exoplatform.social.core.jpa.storage.dao.IdentityDAO;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;

@RunWith(MockitoJUnitRunner.class)
public class HiddenSubFieldReindexUpgradePluginTest {

  private static final int                   BATCH_SIZE    = 250;

  private static final long                  PARENT_ID     = 5L;

  private static final long                  WORK_ID       = 6L;

  private static final long                  HOME_ID       = 7L;

  private static final long                  OTHER_ID      = 9L;

  @Mock
  private ProfilePropertyService             profilePropertyService;

  @Mock
  private IdentityDAO                        identityDAO;

  @Mock
  private IdentityManager                    identityManager;

  @Mock
  private IndexingService                    indexingService;

  private HiddenSubFieldReindexUpgradePlugin plugin;

  @Before
  public void setUp() {
    plugin = new HiddenSubFieldReindexUpgradePlugin(new InitParams(),
                                                    profilePropertyService,
                                                    identityDAO,
                                                    identityManager,
                                                    indexingService);
  }

  @Test
  public void testReindexesOnlyTheIndexedUsersWhoHidASubFieldOrItsParent() {
    when(profilePropertyService.getPropertySettings()).thenReturn(List.of(setting(PARENT_ID, 0L),
                                                                          setting(WORK_ID, PARENT_ID),
                                                                          setting(HOME_ID, PARENT_ID),
                                                                          setting(OTHER_ID, null)));
    when(identityDAO.getIdsByProviderAfterId(OrganizationIdentityProvider.NAME, 0, BATCH_SIZE)).thenReturn(List.of(1L, 2L, 3L, 4L, 5L));
    when(identityDAO.getIdsByProviderAfterId(OrganizationIdentityProvider.NAME, 5L, BATCH_SIZE)).thenReturn(List.of());
    // 1: hid a sub-field; 2: hid a parent property; 3: hid a property with no
    // sub-field; 4: hid a sub-field, disabled; 5: hid a sub-field among others
    when(profilePropertyService.getHiddenProfilePropertyIds(1L)).thenReturn(List.of(WORK_ID));
    when(profilePropertyService.getHiddenProfilePropertyIds(2L)).thenReturn(List.of(PARENT_ID));
    when(profilePropertyService.getHiddenProfilePropertyIds(3L)).thenReturn(List.of(OTHER_ID));
    when(profilePropertyService.getHiddenProfilePropertyIds(4L)).thenReturn(List.of(HOME_ID));
    when(profilePropertyService.getHiddenProfilePropertyIds(5L)).thenReturn(List.of(OTHER_ID, HOME_ID));
    when(identityManager.getIdentity(1L)).thenReturn(identity("1", true));
    when(identityManager.getIdentity(2L)).thenReturn(identity("2", true));
    when(identityManager.getIdentity(4L)).thenReturn(identity("4", false));
    when(identityManager.getIdentity(5L)).thenReturn(identity("5", true));
    // enabled, so that only the check of the hidden settings keeps 3 out
    lenient().when(identityManager.getIdentity(3L)).thenReturn(identity("3", true));

    plugin.processUpgrade("7.2.0", "7.3.0");

    verify(indexingService).reindex(ProfileIndexingServiceConnector.TYPE, "1");
    verify(indexingService).reindex(ProfileIndexingServiceConnector.TYPE, "2");
    verify(indexingService).reindex(ProfileIndexingServiceConnector.TYPE, "5");
    verify(indexingService, never()).reindex(ProfileIndexingServiceConnector.TYPE, "3");
    verify(indexingService, never()).reindex(ProfileIndexingServiceConnector.TYPE, "4");
  }

  @Test
  public void testWithoutASubFieldNothingIsReindexed() {
    when(profilePropertyService.getPropertySettings()).thenReturn(List.of(setting(PARENT_ID, 0L), setting(OTHER_ID, null)));

    plugin.processUpgrade("7.2.0", "7.3.0");

    verify(identityDAO, never()).getIdsByProviderAfterId(anyString(), anyLong(), anyInt());
    verifyNoInteractions(indexingService);
  }

  @Test
  public void testReindexesTheHoldersOfASubFieldThatIsNotShown() {
    ProfilePropertySetting phones = named(PARENT_ID, 0L, "phones");
    ProfilePropertySetting work = named(WORK_ID, PARENT_ID, "phones.work");
    work.setVisible(false);
    ProfilePropertySetting urls = named(OTHER_ID, 0L, "urls");
    urls.setVisible(false);
    ProfilePropertySetting site = named(HOME_ID, OTHER_ID, "urls.site");
    ProfilePropertySetting city = named(20L, null, "city");
    city.setVisible(false);
    when(profilePropertyService.getPropertySettings()).thenReturn(List.of(phones, work, urls, site, city));
    holds("phones.work", 1L);
    holds("phones", 1L, 2L);
    // the holders are read page by page
    when(identityDAO.getIdsHoldingPropertyAfterId(OrganizationIdentityProvider.NAME, "phones", 2L, BATCH_SIZE))
        .thenReturn(List.of(5L));
    holds("urls.site", 3L);
    lenient().when(identityDAO.getIdsHoldingPropertyAfterId(OrganizationIdentityProvider.NAME, "city", 0, BATCH_SIZE))
             .thenReturn(List.of(4L));
    when(identityDAO.getIdsByProviderAfterId(OrganizationIdentityProvider.NAME, 0, BATCH_SIZE))
        .thenReturn(List.of(1L, 2L, 3L, 4L, 5L));
    when(identityDAO.getIdsByProviderAfterId(OrganizationIdentityProvider.NAME, 5L, BATCH_SIZE)).thenReturn(List.of());
    when(identityManager.getIdentity(1L)).thenReturn(identity("1", true));
    when(identityManager.getIdentity(2L)).thenReturn(identity("2", true));
    when(identityManager.getIdentity(3L)).thenReturn(identity("3", true));
    when(identityManager.getIdentity(5L)).thenReturn(identity("5", true));

    plugin.processUpgrade("7.2.0", "7.3.0");

    verify(indexingService).reindex(ProfileIndexingServiceConnector.TYPE, "1");
    verify(indexingService).reindex(ProfileIndexingServiceConnector.TYPE, "2");
    verify(indexingService).reindex(ProfileIndexingServiceConnector.TYPE, "3");
    verify(indexingService).reindex(ProfileIndexingServiceConnector.TYPE, "5");
    verify(indexingService, never()).reindex(ProfileIndexingServiceConnector.TYPE, "4");
  }

  private void holds(String propertyName, Long... identityIds) {
    when(identityDAO.getIdsHoldingPropertyAfterId(OrganizationIdentityProvider.NAME, propertyName, 0, BATCH_SIZE))
        .thenReturn(List.of(identityIds));
  }

  private static ProfilePropertySetting named(long id, Long parentId, String propertyName) {
    ProfilePropertySetting setting = setting(id, parentId);
    setting.setPropertyName(propertyName);
    return setting;
  }

  private static ProfilePropertySetting setting(long id, Long parentId) {
    ProfilePropertySetting setting = new ProfilePropertySetting();
    setting.setId(id);
    setting.setParentId(parentId);
    setting.setVisible(true);
    return setting;
  }

  private static Identity identity(String id, boolean enabled) {
    Identity identity = new Identity(id);
    identity.setEnable(enabled);
    return identity;
  }

}
