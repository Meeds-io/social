/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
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
package io.meeds.social.activity.plugin;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.manager.ActivityManager;

import io.meeds.portal.plugin.AclPlugin;

/**
 * The permissions of a user on an activity: an anonymous user (a null identity)
 * has none, and the answer is the same whether the activity exists or not.
 */
@RunWith(MockitoJUnitRunner.class)
public class ActivityAclPluginTest {

  private static final String   ACTIVITY_ID = "12";

  private static final String   MISSING_ID  = "404";

  @Mock
  private ActivityManager       activityManager;

  @InjectMocks
  private ActivityAclPlugin     activityAclPlugin;

  /**
   * An anonymous user can't view an existing activity, the answer is not a
   * failure (the manager can't tell whether an anonymous user may view an
   * activity), and the manager is not asked.
   */
  @Test
  public void anonymousUserHasNoPermissionOnAnExistingActivity() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    lenient().when(activityManager.getActivity(ACTIVITY_ID)).thenReturn(activity);
    // As the manager does: it reads the user name of the identity it is given
    lenient().when(activityManager.isActivityViewable(any(ExoSocialActivity.class), isNull()))
             .thenThrow(new NullPointerException("No identity"));

    assertFalse(activityAclPlugin.hasPermission(ACTIVITY_ID, AclPlugin.VIEW_PERMISSION_TYPE, null));
    assertFalse(activityAclPlugin.hasPermission(ACTIVITY_ID, AclPlugin.EDIT_PERMISSION_TYPE, null));
    assertFalse(activityAclPlugin.hasPermission(ACTIVITY_ID, AclPlugin.DELETE_PERMISSION_TYPE, null));
    assertFalse(activityAclPlugin.hasPermission(ACTIVITY_ID, ActivityAclPlugin.MANAGE_PERMISSION_TYPE, null));
    verify(activityManager, never()).isActivityViewable(nullable(ExoSocialActivity.class), nullable(Identity.class));
  }

  /**
   * An anonymous user gets the same answer for an activity that doesn't exist.
   */
  @Test
  public void anonymousUserHasNoPermissionOnAMissingActivity() {
    assertFalse(activityAclPlugin.hasPermission(MISSING_ID, AclPlugin.VIEW_PERMISSION_TYPE, null));
  }

  /**
   * A signed-in user who may view the activity is told so.
   */
  @Test
  public void userHasPermissionOnAnActivityTheyMayView() {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    Identity identity = new Identity("mary");
    when(activityManager.getActivity(ACTIVITY_ID)).thenReturn(activity);
    when(activityManager.isActivityViewable(activity, identity)).thenReturn(true);

    assertTrue(activityAclPlugin.hasPermission(ACTIVITY_ID, AclPlugin.VIEW_PERMISSION_TYPE, identity));
  }

  /**
   * A signed-in user has no permission on an activity that doesn't exist.
   */
  @Test
  public void userHasNoPermissionOnAMissingActivity() {
    assertFalse(activityAclPlugin.hasPermission(MISSING_ID, AclPlugin.VIEW_PERMISSION_TYPE, new Identity("mary")));
  }

}
