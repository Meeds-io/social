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
package org.exoplatform.social.rest.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;

import javax.ws.rs.core.CacheControl;
import javax.ws.rs.core.EntityTag;
import javax.ws.rs.core.HttpHeaders;
import javax.ws.rs.core.Request;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.UriInfo;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.social.core.activity.model.ActivityStream;
import org.exoplatform.social.core.activity.model.ActivityStreamImpl;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.rest.api.EntityBuilder;
import org.exoplatform.social.rest.api.RestUtils;
import org.exoplatform.social.rest.entity.ActivityEntity;
import org.exoplatform.social.rest.entity.CollectionEntity;
import org.exoplatform.social.rest.entity.IdentityEntity;
import org.exoplatform.social.rest.entity.ProfileEntity;
import org.exoplatform.social.rest.entity.SpaceEntity;
import org.exoplatform.social.rest.impl.activity.ActivityRest;
import org.exoplatform.social.rest.impl.identity.IdentityRest;
import org.exoplatform.social.rest.impl.space.SpaceRest;
import org.exoplatform.social.rest.impl.user.UserRest;

/**
 * The answers that carry profiles and set an expiry or a Last-Modified are
 * private to their reader, a 304 included. The space answers are checked again
 * at each read, and the tag of a profile answer changes with the settings it
 * reads.
 */
@RunWith(MockitoJUnitRunner.Silent.class)
public class ProfileAnswerCacheControlTest {

  @Mock
  private IdentityManager            identityManager;

  @Mock
  private SpaceService               spaceService;

  @Mock
  private ProfilePropertyService     profilePropertyService;

  @Mock
  private Request                    request;

  @Mock
  private UriInfo                    uriInfo;

  private MockedStatic<EntityBuilder> entityBuilder;

  private MockedStatic<RestUtils>     restUtils;

  @Before
  public void setUp() {
    ConversationState.setCurrent(new ConversationState(new org.exoplatform.services.security.Identity("alice")));
    entityBuilder = mockStatic(EntityBuilder.class);
    entityBuilder.when(() -> EntityBuilder.buildEntityIdentity(any(Identity.class), any(), any()))
                 .thenReturn(new IdentityEntity());
    entityBuilder.when(() -> EntityBuilder.buildEntityProfile(any(Profile.class), any(), any()))
                 .thenReturn(new ProfileEntity());
    entityBuilder.when(() -> EntityBuilder.buildEntityFromSpace(any(), any(), any(), any())).thenReturn(new SpaceEntity());
    entityBuilder.when(() -> EntityBuilder.buildEntityFromSpaces(any(), any(), anyInt(), anyInt(), any(), any()))
                 .thenReturn(new CollectionEntity(Collections.emptyList(), "spaces", 0, 0));
    entityBuilder.when(() -> EntityBuilder.getResponseBuilder(any(CollectionEntity.class), any(), any(), any()))
                 .thenAnswer(invocation -> Response.ok());
    restUtils = mockStatic(RestUtils.class);
    restUtils.when(() -> RestUtils.canAccessAnonymousResources(any(), any(), any(), any())).thenReturn(true);
  }

  @After
  public void tearDown() {
    restUtils.close();
    entityBuilder.close();
    ConversationState.setCurrent(null);
  }

  @Test
  public void testSpaceUsersAnswerIsPrivate() throws Exception {
    Space space = new Space();
    when(spaceService.getSpaceById("1")).thenReturn(space);
    when(spaceService.canViewSpace(space, "alice")).thenReturn(true);
    @SuppressWarnings("unchecked")
    ListAccess<Identity> members = mock(ListAccess.class);
    when(members.load(anyInt(), anyInt())).thenReturn(new Identity[0]);
    when(identityManager.getSpaceIdentityByProfileFilter(any(), any(), any(), any(Boolean.class))).thenReturn(members);
    SpaceRest spaceRest = spaceRest();

    assertRevalidated(() -> spaceRest.getSpaceMembers(uriInfo, request, "1", null, null, 1, 10, false, null));
  }

  @Test
  public void testSpaceAnswerIsPrivate() throws Exception {
    when(spaceService.getSpaceById("1")).thenReturn(new Space());
    SpaceRest spaceRest = spaceRest();

    assertRevalidated(() -> spaceRest.getSpaceById(uriInfo, request, "1", null));
  }

  @Test
  public void testSpacesAnswerIsPrivate() throws Exception {
    SpaceRest spaceRest = spaceRest();

    assertRevalidated(() -> spaceRest.getSpaces(uriInfo, request, null, null, null, null, 1, 0, null, null, null, null,
                                                false, false, null, null, null, null, null, false, null, null));
  }

  @Test
  public void testSpacesByIdsAnswerIsPrivate() {
    Response response = spaceRest().getSpacesByIds(uriInfo, List.of("1"), "managers");

    assertRevalidated(response, 200);
  }

  @Test
  public void testActivityAnswerIsPrivate() throws Exception {
    ActivityRest activityRest = activityRest();

    assertRevalidated(() -> activityRest.getActivityById(uriInfo, request, "5", null));
  }

  @Test
  public void testUserAnswerIsPrivate() throws Exception {
    Identity identity = identity();
    when(identityManager.getOrCreateUserIdentity("bob")).thenReturn(identity);
    UserRest userRest = userRest();

    assertPrivate(() -> userRest.getUserById(uriInfo, request, "bob", null));
  }

  @Test
  public void testIdentityByIdAnswerIsPrivate() throws Exception {
    Identity identity = identity();
    when(identityManager.getIdentity(anyLong())).thenReturn(identity);
    IdentityRest identityRest = new IdentityRest(identityManager, profilePropertyService);

    assertPrivate(() -> identityRest.getIdentityById(uriInfo, request, 7L, null));
  }

  @Test
  public void testIdentityByRemoteIdAnswerIsPrivate() throws Exception {
    Identity identity = identity();
    when(identityManager.getOrCreateIdentity(anyString(), anyString())).thenReturn(identity);
    IdentityRest identityRest = new IdentityRest(identityManager, profilePropertyService);

    assertPrivate(() -> identityRest.getIdentityByProviderIdAndRemoteId(uriInfo, request, "organization", "bob", null));
  }

  @Test
  public void testUserAnswerTagFollowsTheSettings() throws Exception {
    Identity identity = identity();
    when(identityManager.getOrCreateUserIdentity("bob")).thenReturn(identity);
    UserRest userRest = userRest();

    assertTagFollowsTheSettings(() -> userRest.getUserById(uriInfo, request, "bob", null));
  }

  @Test
  public void testIdentityByIdAnswerTagFollowsTheSettings() throws Exception {
    Identity identity = identity();
    when(identityManager.getIdentity(anyLong())).thenReturn(identity);
    IdentityRest identityRest = new IdentityRest(identityManager, profilePropertyService);

    assertTagFollowsTheSettings(() -> identityRest.getIdentityById(uriInfo, request, 7L, null));
  }

  @Test
  public void testIdentityByRemoteIdAnswerTagFollowsTheSettings() throws Exception {
    Identity identity = identity();
    when(identityManager.getOrCreateIdentity(anyString(), anyString())).thenReturn(identity);
    IdentityRest identityRest = new IdentityRest(identityManager, profilePropertyService);

    assertTagFollowsTheSettings(() -> identityRest.getIdentityByProviderIdAndRemoteId(uriInfo,
                                                                                      request,
                                                                                      "organization",
                                                                                      "bob",
                                                                                      null));
  }

  /** A post answer embeds profiles, so its tag changes with the settings too */
  @Test
  public void testActivityAnswerTagFollowsTheSettings() throws Exception {
    ActivityRest activityRest = activityRest();

    assertTagFollowsTheSettings(() -> activityRest.getActivityById(uriInfo, request, "5", null));
  }

  private ActivityRest activityRest() {
    Identity identity = identity();
    when(identityManager.getOrCreateIdentity(anyString(), anyString())).thenReturn(identity);
    when(identityManager.getOrCreateUserIdentity("bob")).thenReturn(identity);
    when(identityManager.getIdentity("7")).thenReturn(identity);
    ActivityStreamImpl stream = new ActivityStreamImpl();
    stream.setType(ActivityStream.Type.USER);
    stream.setPrettyId("bob");
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setPosterId("7");
    activity.setActivityStream(stream);
    ActivityManager activityManager = mock(ActivityManager.class);
    when(activityManager.getActivity("5")).thenReturn(activity);
    when(activityManager.isActivityViewable(any(), any())).thenReturn(true);
    entityBuilder.when(() -> EntityBuilder.buildEntityFromActivity(any(), any(), any(), any()))
                 .thenReturn(new ActivityEntity());
    return new ActivityRest(activityManager, identityManager, spaceService, null);
  }

  private UserRest userRest() {
    return new UserRest(null, null, identityManager, null, null, spaceService, null, null, null, null,
                        profilePropertyService, null, null, mock(org.exoplatform.commons.api.settings.SettingService.class),
                        null, null, null, null, null, null);
  }

  private SpaceRest spaceRest() {
    return new SpaceRest(spaceService, null, null, identityManager, null, null, null);
  }

  private Identity identity() {
    Identity identity = new Identity("7");
    identity.setProfile(new Profile(identity));
    return identity;
  }

  private void assertPrivate(Callable<Response> answer) throws Exception {
    when(request.evaluatePreconditions(any(EntityTag.class))).thenReturn(null);
    assertPrivate(answer.call(), 200);

    when(request.evaluatePreconditions(any(EntityTag.class))).thenReturn(Response.notModified());
    assertPrivate(answer.call(), 304);
  }

  private void assertRevalidated(Callable<Response> answer) throws Exception {
    when(request.evaluatePreconditions(any(EntityTag.class))).thenReturn(null);
    assertRevalidated(answer.call(), 200);

    when(request.evaluatePreconditions(any(EntityTag.class))).thenReturn(Response.notModified());
    assertRevalidated(answer.call(), 304);
  }

  private void assertRevalidated(Response response, int status) {
    assertPrivate(response, status);
    assertTrue(((CacheControl) response.getMetadata().getFirst(HttpHeaders.CACHE_CONTROL)).isNoCache());
    assertNull(response.getMetadata().getFirst(HttpHeaders.EXPIRES));
  }

  private void assertTagFollowsTheSettings(Callable<Response> answer) throws Exception {
    when(request.evaluatePreconditions(any(EntityTag.class))).thenReturn(null);
    entityBuilder.when(EntityBuilder::getProfileSettingsEtagValue).thenReturn(1);
    Object tag = answer.call().getMetadata().getFirst(HttpHeaders.ETAG);
    assertNotNull(tag);
    assertEquals(tag, answer.call().getMetadata().getFirst(HttpHeaders.ETAG));

    entityBuilder.when(EntityBuilder::getProfileSettingsEtagValue).thenReturn(2);
    assertNotEquals(tag, answer.call().getMetadata().getFirst(HttpHeaders.ETAG));
  }

  private void assertPrivate(Response response, int status) {
    assertEquals(status, response.getStatus());
    CacheControl cacheControl = (CacheControl) response.getMetadata().getFirst(HttpHeaders.CACHE_CONTROL);
    assertNotNull(cacheControl);
    assertTrue(cacheControl.isPrivate());
    assertEquals(-1, cacheControl.getMaxAge());
  }

}
