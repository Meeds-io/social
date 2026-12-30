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
package org.exoplatform.social.rest.api;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.ws.rs.core.UriInfo;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.services.rest.ApplicationContext;
import org.exoplatform.services.rest.impl.ApplicationContextImpl;
import org.exoplatform.social.core.binding.spi.GroupSpaceBindingService;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.rest.entity.DataEntity;
import org.exoplatform.social.rest.entity.ProfileEntity;
import org.exoplatform.social.rest.impl.spacemembership.SpaceMembershipRest.MembershipType;

/**
 * The users listed for a space ask once which of them a group brought in. The
 * profile of a user itself is left out: only what the space adds is built.
 */
public class EntityBuilderGroupBoundTest {

  private static final String           SPACE_ID  = "1";

  private static final List<String>     USERNAMES = List.of("john", "mary", "demo");

  private SpaceService                  spaceService;

  private IdentityManager               identityManager;

  private GroupSpaceBindingService      bindingService;

  private Space                         space;

  private ApplicationContext            previousContext;

  private MockedStatic<CommonsUtils>    commonsUtils;

  private MockedStatic<EntityBuilder>   entityBuilder;

  @Before
  public void setUp() throws Exception {
    spaceService = mock(SpaceService.class);
    identityManager = mock(IdentityManager.class);
    bindingService = mock(GroupSpaceBindingService.class);
    setStaticField("spaceService", spaceService);
    setStaticField("identityManager", identityManager);

    space = new Space();
    space.setId(SPACE_ID);
    space.setPrettyName("space1");
    space.setMembers(USERNAMES.toArray(new String[0]));
    for (String username : USERNAMES) {
      when(identityManager.getOrCreateUserIdentity(username)).thenReturn(newIdentity(username));
    }
    when(spaceService.isMember(space, "john")).thenReturn(true);
    when(spaceService.isMember(space, "mary")).thenReturn(true);
    when(spaceService.isMember(space, "demo")).thenReturn(true);
    when(bindingService.getBoundUsers(SPACE_ID, Set.copyOf(USERNAMES))).thenReturn(Set.of("john", "demo"));

    previousContext = ApplicationContextImpl.getCurrent();
    ApplicationContextImpl.setCurrent(mock(ApplicationContext.class));
    commonsUtils = mockStatic(CommonsUtils.class);
    commonsUtils.when(() -> CommonsUtils.getService(GroupSpaceBindingService.class)).thenReturn(bindingService);
    Method profileBuilder = EntityBuilder.class.getMethod("buildEntityProfile", Profile.class, String.class, String.class);
    entityBuilder = mockStatic(EntityBuilder.class,
                               invocation -> profileBuilder.equals(invocation.getMethod()) ? new ProfileEntity()
                                                                                           : invocation.callRealMethod());
  }

  @After
  public void tearDown() throws Exception {
    entityBuilder.close();
    commonsUtils.close();
    ApplicationContextImpl.setCurrent(previousContext);
    setStaticField("spaceService", null);
    setStaticField("identityManager", null);
  }

  @Test
  public void testMembershipsAskOnceForTheListedMembers() {
    for (String expand : List.of("users,binding", "users,all")) {
      assertEquals(Arrays.asList(true, false, true), groupBoundFlags(listMemberships(expand)));
    }
    verify(bindingService, times(2)).getBoundUsers(SPACE_ID, Set.copyOf(USERNAMES));
    verify(bindingService, never()).countUserBindings(anyString(), anyString());
  }

  @Test
  public void testMembershipsWithoutTheFieldAskNothing() {
    assertEquals(Arrays.asList(null, null, null), groupBoundFlags(listMemberships("users,settings")));
    // no profile is built without "users"
    assertEquals(3, listMemberships("binding").size());

    verifyNoInteractions(bindingService);
  }

  @Test
  public void testMemberNamedOtherwiseByItsProfileIsAskedAlone() {
    when(identityManager.getOrCreateUserIdentity("mary")).thenReturn(newIdentity("Mary"));
    when(bindingService.countUserBindings(SPACE_ID, "Mary")).thenReturn(1L);

    assertEquals(Arrays.asList(true, true, true), groupBoundFlags(listMemberships("users,binding")));
    verify(bindingService).countUserBindings(SPACE_ID, "Mary");
    verify(bindingService, never()).countUserBindings(SPACE_ID, "john");
  }

  @Test
  public void testMembershipsOfAllMembersAskOnce() {
    List<DataEntity> memberships = EntityBuilder.buildSpaceMemberships(spaceService,
                                                                       List.of(space),
                                                                       null,
                                                                       MembershipType.MEMBER,
                                                                       0,
                                                                       "",
                                                                       "users,binding");

    assertEquals(Arrays.asList(true, false, true), groupBoundFlags(memberships));
    verify(bindingService).getBoundUsers(SPACE_ID, Set.copyOf(USERNAMES));
    verify(bindingService, never()).countUserBindings(anyString(), anyString());
  }

  @Test
  public void testListedUsersOfASpaceAskOnce() {
    Identity[] identities = USERNAMES.stream().map(EntityBuilderGroupBoundTest::newIdentity).toArray(Identity[]::new);

    List<DataEntity> users = EntityBuilder.buildEntityProfiles(space, identities, "", "binding");

    assertEquals(Arrays.asList(true, false, true), users.stream().map(user -> user.get("isGroupBound")).toList());
    verify(bindingService).getBoundUsers(SPACE_ID, Set.copyOf(USERNAMES));
    verify(bindingService, never()).countUserBindings(anyString(), anyString());

    users = EntityBuilder.buildEntityProfiles(space, identities, "", "settings");
    assertEquals(Arrays.asList(null, null, null), users.stream().map(user -> user.get("isGroupBound")).toList());
    verify(bindingService).getBoundUsers(SPACE_ID, Set.copyOf(USERNAMES));
  }

  private List<DataEntity> listMemberships(String expand) {
    return EntityBuilder.buildSpaceMemberships(spaceService,
                                               space,
                                               USERNAMES.stream().map(EntityBuilderGroupBoundTest::newIdentity).toList(),
                                               MembershipType.MEMBER,
                                               mock(UriInfo.class),
                                               expand);
  }

  private static List<Object> groupBoundFlags(List<DataEntity> memberships) {
    List<Object> flags = new ArrayList<>();
    for (DataEntity membership : memberships) {
      flags.add(((Map<?, ?>) membership.get("user")).get("isGroupBound"));
    }
    return flags;
  }

  private static Identity newIdentity(String username) {
    return new Identity(OrganizationIdentityProvider.NAME, username);
  }

  private static void setStaticField(String name, Object value) throws Exception {
    Field field = EntityBuilder.class.getDeclaredField(name);
    field.setAccessible(true); // NOSONAR
    field.set(null, value);
  }

}
