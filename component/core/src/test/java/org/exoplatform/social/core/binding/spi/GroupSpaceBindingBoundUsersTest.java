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
package org.exoplatform.social.core.binding.spi;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import org.junit.Test;

import org.exoplatform.social.core.binding.impl.GroupSpaceBindingServiceImpl;
import org.exoplatform.social.core.jpa.storage.RDBMSGroupSpaceBindingStorageImpl;
import org.exoplatform.social.core.jpa.storage.dao.UserSpaceBindingDAO;
import org.exoplatform.social.core.storage.api.GroupSpaceBindingStorage;

public class GroupSpaceBindingBoundUsersTest {

  private static final List<String> USERNAMES = List.of("john", "mary", "demo");

  @Test
  public void testAnotherStorageAsksForEachName() {
    GroupSpaceBindingStorage storage = mock(GroupSpaceBindingStorage.class);
    when(storage.getBoundUsers(anyString(), any())).thenCallRealMethod();
    when(storage.countUserBindings("1", "john")).thenReturn(2L);

    assertEquals(Set.of("john"), storage.getBoundUsers("1", USERNAMES));
  }

  @Test
  public void testAnotherServiceAsksForEachName() {
    GroupSpaceBindingService service = mock(GroupSpaceBindingService.class);
    when(service.getBoundUsers(anyString(), any())).thenCallRealMethod();
    when(service.countUserBindings("1", "mary")).thenReturn(1L);

    assertEquals(Set.of("mary"), service.getBoundUsers("1", USERNAMES));
  }

  @Test
  public void testServiceAsksTheStorageForTheWholeList() throws Exception {
    GroupSpaceBindingStorage storage = mock(GroupSpaceBindingStorage.class);
    when(storage.getBoundUsers("1", USERNAMES)).thenReturn(Set.of("john"));
    GroupSpaceBindingService service = new GroupSpaceBindingServiceImpl(null, storage, null, null);

    assertEquals(Set.of("john"), service.getBoundUsers("1", USERNAMES));
    verify(storage, never()).countUserBindings(anyString(), anyString());
  }

  @Test
  public void testNamesStoredAsGivenNeedNoOtherQuestion() {
    UserSpaceBindingDAO userSpaceBindingDAO = mock(UserSpaceBindingDAO.class);
    when(userSpaceBindingDAO.findBoundUserNames(eq(1L), any())).thenReturn(List.of("john"));

    assertEquals(Set.of("john"), newStorage(userSpaceBindingDAO).getBoundUsers("1", USERNAMES));
    verify(userSpaceBindingDAO, never()).countUserBindings(anyLong(), anyString());
  }

  /**
   * A case-insensitive database matches a binding stored as 'Mary' with the name
   * 'mary': the database answers for each name it didn't return as given.
   */
  @Test
  public void testNameStoredOtherwiseIsAnsweredByTheDatabase() {
    UserSpaceBindingDAO userSpaceBindingDAO = mock(UserSpaceBindingDAO.class);
    when(userSpaceBindingDAO.findBoundUserNames(eq(1L), any())).thenReturn(List.of("john", "Mary"));
    when(userSpaceBindingDAO.countUserBindings(1L, "mary")).thenReturn(1L);

    assertEquals(Set.of("john", "mary"), newStorage(userSpaceBindingDAO).getBoundUsers("1", USERNAMES));
    verify(userSpaceBindingDAO, never()).countUserBindings(1L, "john");
    verify(userSpaceBindingDAO).countUserBindings(1L, "demo");
  }

  private GroupSpaceBindingStorage newStorage(UserSpaceBindingDAO userSpaceBindingDAO) {
    return new RDBMSGroupSpaceBindingStorageImpl(null, null, null, userSpaceBindingDAO, null, null, null);
  }

}
