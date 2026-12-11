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
package org.exoplatform.social.core.identity;

import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.Test;
import org.mockito.ArgumentCaptor;

import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.UserStatus;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.profile.ProfileFilter;
import org.exoplatform.social.core.storage.api.IdentityStorage;

@SuppressWarnings("deprecation")
public class SocialUserSearchServiceImplTest {

  /**
   * The organization-level search has no viewer and lists users for
   * administrators: it matches the e-mail address of every user, the ones
   * their owners hide included
   */
  @Test
  public void testSearchMatchesEveryEmailAddress() throws Exception {
    IdentityStorage identityStorage = mock(IdentityStorage.class);
    OrganizationService organizationService = mock(OrganizationService.class);
    ArgumentCaptor<ProfileFilter> filterCaptor = ArgumentCaptor.forClass(ProfileFilter.class);
    when(identityStorage.getIdentitiesForMentionsCount(eq(OrganizationIdentityProvider.NAME),
                                                       filterCaptor.capture(),
                                                       any())).thenReturn(0);

    new SocialUserSearchServiceImpl(organizationService, identityStorage).searchUsers("john@example.com", UserStatus.ENABLED)
                                                                         .getSize();

    assertTrue(filterCaptor.getValue().isSearchEmail());
    assertTrue(filterCaptor.getValue().isSearchHiddenEmail());
  }
}
