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
package org.exoplatform.social.rest.impl.activity;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.cache.ExoCache;
import org.exoplatform.services.rest.impl.ContainerResponse;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.core.storage.api.IdentityStorage;
import org.exoplatform.social.rest.api.EntityBuilder;
import org.exoplatform.social.rest.entity.CollectionEntity;
import org.exoplatform.social.rest.entity.DataEntity;
import org.exoplatform.social.service.test.AbstractResourceTest;

public class ActivityCommentCountsRestTest extends AbstractResourceTest {

  private ActivityManager activityManager;

  private ActivityRest    activityRest;

  private Identity        rootIdentity;

  private Identity        maryIdentity;

  @Override
  public void setUp() throws Exception {
    super.setUp();
    System.setProperty("gatein.email.domain.url", "localhost:8080");

    IdentityStorage identityStorage = getContainer().getComponentInstanceOfType(IdentityStorage.class);
    activityManager = getContainer().getComponentInstanceOfType(ActivityManager.class);
    rootIdentity = new Identity("organization", "root");
    maryIdentity = new Identity("organization", "mary");
    identityStorage.saveIdentity(rootIdentity);
    identityStorage.saveIdentity(maryIdentity);

    // The entity builder keeps the services of the first container that used
    // it: its counts have to come from the services of this one
    ReflectionTestUtils.setField(EntityBuilder.class, "activityManager", activityManager);

    activityRest = new ActivityRest(activityManager,
                                    identityManager,
                                    getContainer().getComponentInstanceOfType(SpaceService.class),
                                    null);
    registry(activityRest);
    restartTransaction();
    startSessionAs("root");
  }

  @Override
  public void tearDown() throws Exception {
    ReflectionTestUtils.setField(EntityBuilder.class, "activityManager", null);
    removeResource(activityRest.getClass());
    super.tearDown();
  }

  public void testStreamPageGivesTheNumbersOfEachPost() throws Exception {
    ExoSocialActivity first = createActivity();
    ExoSocialActivity comment = createComment(first, null);
    createComment(first, comment);
    createComment(first, comment);
    createComment(first, null);
    ExoSocialActivity second = createActivity();
    ExoSocialActivity secondComment = createComment(second, null);
    ExoSocialActivity third = createActivity();
    getContainer().getComponentInstanceOfType(CacheService.class).getAllCacheInstances().forEach(ExoCache::clearCache);

    Map<String, String> expected = Map.of(first.getId(), "2/4", second.getId(), "1/1", third.getId(), "0/0");
    assertEquals(expected, readNumbers());
    // The posts are in cache
    assertEquals(expected, readNumbers());

    createComment(second, secondComment);
    activityManager.deleteComment(first, comment);
    assertEquals(Map.of(first.getId(), "1/1", second.getId(), "1/2", third.getId(), "0/0"), readNumbers());
  }

  /**
   * @return for each post of the stream page, its number of comments and its
   *         number of comments and replies
   */
  private Map<String, String> readNumbers() throws Exception {
    restartTransaction();
    ContainerResponse response = service("GET",
                                         getURLResource("activities?limit=10&expand=commentsPreview,totalCommentsCount"),
                                         "",
                                         null,
                                         null);
    assertNotNull(response);
    assertEquals(200, response.getStatus());
    CollectionEntity collection = (CollectionEntity) response.getEntity();
    List<? extends DataEntity> activities = collection.getEntities();
    return activities.stream()
                     .collect(Collectors.toMap(activity -> (String) activity.get("id"),
                                               activity -> activity.get("commentsCount") + "/"
                                                   + activity.get("totalCommentsCount")));
  }

  private ExoSocialActivity createActivity() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setTitle("activity");
    activityManager.saveActivityNoReturn(rootIdentity, activity);
    return activity;
  }

  private ExoSocialActivity createComment(ExoSocialActivity activity, ExoSocialActivity parentComment) {
    ExoSocialActivity comment = new ExoSocialActivityImpl();
    comment.setTitle("comment");
    comment.setUserId(maryIdentity.getId());
    if (parentComment != null) {
      comment.setParentCommentId(parentComment.getId());
    }
    activityManager.saveComment(activity, comment);
    return comment;
  }

}
