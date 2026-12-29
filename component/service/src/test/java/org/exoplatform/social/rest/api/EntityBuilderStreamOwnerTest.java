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

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import org.exoplatform.social.core.activity.model.ActivityStream;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.manager.IdentityManager;

/**
 * The stream owner of an activity is looked up by the type of its stream, so
 * that a space activity costs no user lookup.
 */
public class EntityBuilderStreamOwnerTest {

  private static final int PAGE_SIZE = 5;

  private IdentityManager  identityManager;

  private ActivityManager  activityManager;

  private Identity         userIdentity;

  private Identity         spaceIdentity;

  @Before
  public void setUp() throws Exception {
    identityManager = mock(IdentityManager.class);
    activityManager = mock(ActivityManager.class);
    userIdentity = mock(Identity.class);
    spaceIdentity = mock(Identity.class);
    setStaticField("identityManager", identityManager);
    setStaticField("activityManager", activityManager);
  }

  @After
  public void tearDown() throws Exception {
    setStaticField("identityManager", null);
    setStaticField("activityManager", null);
  }

  @Test
  public void testSpaceActivitiesAndCommentsLookUpNoUser() throws Exception {
    when(identityManager.getOrCreateSpaceIdentity("testspace")).thenReturn(spaceIdentity);
    List<ExoSocialActivity> page = new ArrayList<>();
    for (int i = 0; i < PAGE_SIZE; i++) {
      ExoSocialActivity activity = activity(String.valueOf(i), "testspace", ActivityStream.Type.SPACE);
      ExoSocialActivity comment = new ExoSocialActivityImpl();
      comment.isComment(true);
      comment.setParentId(activity.getId());
      when(activityManager.getParentActivity(comment)).thenReturn(activity);
      page.add(activity);
      page.add(comment);
    }

    for (ExoSocialActivity item : page) {
      assertSame(spaceIdentity, getStreamOwnerIdentity(item));
    }

    verify(identityManager, never()).getOrCreateUserIdentity(nullable(String.class));
    verify(identityManager, times(2 * PAGE_SIZE)).getOrCreateSpaceIdentity("testspace");
  }

  @Test
  public void testMissingOwnerIsNotTakenFromTheOtherType() throws Exception {
    when(identityManager.getOrCreateUserIdentity("name")).thenReturn(userIdentity);
    when(identityManager.getOrCreateSpaceIdentity("other")).thenReturn(spaceIdentity);

    assertNull(getStreamOwnerIdentity(activity("1", "name", ActivityStream.Type.SPACE)));
    assertNull(getStreamOwnerIdentity(activity("2", "other", ActivityStream.Type.USER)));
  }

  @Test
  public void testUnknownStreamTypeLooksUpUserThenSpace() throws Exception {
    when(identityManager.getOrCreateUserIdentity("john")).thenReturn(userIdentity);
    when(identityManager.getOrCreateSpaceIdentity("testspace")).thenReturn(spaceIdentity);
    when(identityManager.getOrCreateUserIdentity("both")).thenReturn(userIdentity);
    when(identityManager.getOrCreateSpaceIdentity("both")).thenReturn(spaceIdentity);

    assertSame(userIdentity, getStreamOwnerIdentity(activity("1", "john", null)));
    assertSame(spaceIdentity, getStreamOwnerIdentity(activity("2", "testspace", null)));
    assertSame("The user is looked up first", userIdentity, getStreamOwnerIdentity(activity("3", "both", null)));
  }

  private ExoSocialActivity activity(String id, String streamOwner, ActivityStream.Type streamType) {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setId(id);
    activity.setStreamOwner(streamOwner);
    activity.getActivityStream().setType(streamType);
    return activity;
  }

  private Identity getStreamOwnerIdentity(ExoSocialActivity activity) throws Exception {
    Method method = EntityBuilder.class.getDeclaredMethod("getStreamOwnerIdentity", ExoSocialActivity.class);
    method.setAccessible(true); // NOSONAR
    return (Identity) method.invoke(null, activity);
  }

  private void setStaticField(String name, Object value) throws Exception {
    Field field = EntityBuilder.class.getDeclaredField(name);
    field.setAccessible(true); // NOSONAR
    field.set(null, value);
  }

}
