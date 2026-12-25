/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
package org.exoplatform.social.service.test;

import static org.junit.Assert.assertSame;

import java.lang.reflect.Field;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.runner.RunWith;
import org.junit.runners.Suite;
import org.junit.runners.Suite.SuiteClasses;

import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.social.rest.api.EntityBuilderGroupBoundTest;
import org.exoplatform.social.rest.api.EntityBuilderProfilePropertyListingTest;
import org.exoplatform.social.rest.api.EntityBuilderHiddenProfilePropertyTest;
import org.exoplatform.social.rest.api.EntityBuilderProfilePropertyTest;
import org.exoplatform.social.rest.api.EntityBuilderReactionsTest;
import org.exoplatform.social.rest.api.EntityBuilderReportsTest;
import org.exoplatform.social.rest.api.EntityBuilderStreamOwnerTest;
import org.exoplatform.social.rest.api.EntityBuilderUnreadMetadataTest;
import org.exoplatform.social.rest.entity.SpaceEntityTest;
import org.exoplatform.social.rest.impl.ProfileAnswerCacheControlTest;
import org.exoplatform.social.rest.impl.attachment.AttachmentRestTest;
import org.exoplatform.social.rest.impl.complementaryfilter.ComplementaryFilterRestTest;
import org.exoplatform.social.service.rest.PeopleRestHiddenPositionTest;
import org.exoplatform.social.service.rest.PeopleRestServiceViewerTest;
import org.exoplatform.social.websocket.ActivityStreamWebSocketServiceTest;
import org.exoplatform.social.websocket.SpaceWebNotificationWebSocketServiceTest;

import io.meeds.social.report.listener.ReportWebSocketBroadcastListenerTest;
import io.meeds.social.report.rest.ActivityReportRestTest;

@RunWith(Suite.class)
@SuiteClasses({
  UtilTest.class,
  EntityBuilderProfilePropertyTest.class,
  EntityBuilderHiddenProfilePropertyTest.class,
  EntityBuilderProfilePropertyListingTest.class,
  EntityBuilderReactionsTest.class,
  EntityBuilderReportsTest.class,
  EntityBuilderGroupBoundTest.class,
  EntityBuilderStreamOwnerTest.class,
  EntityBuilderUnreadMetadataTest.class,
  SpaceEntityTest.class,
  ProfileAnswerCacheControlTest.class,
  ReportWebSocketBroadcastListenerTest.class,
  SpaceWebNotificationWebSocketServiceTest.class,
  ActivityStreamWebSocketServiceTest.class,
  ActivityReportRestTest.class,
  PeopleRestServiceViewerTest.class,
  PeopleRestHiddenPositionTest.class,
  ComplementaryFilterRestTest.class,
  AttachmentRestTest.class,
  })
public class NoContainerTestSuite {

  private static ExoContainer topContainerBefore;

  @BeforeClass
  public static void setUp() throws Exception {
    topContainerBefore = getTopContainerField();
  }

  /**
   * A service lookup through ExoContainerContext boots a RootContainer when
   * none exists, and InitContainerTestSuite then fails when it runs after this
   * suite in the same JVM. This fails on the suite that boots it, whatever the
   * order surefire runs the suites in.
   */
  @AfterClass
  public static void tearDown() throws Exception {
    assertSame("A test of NoContainerTestSuite booted a Kernel container: stub its ExoContainerContext lookup",
               topContainerBefore,
               getTopContainerField());
  }

  private static ExoContainer getTopContainerField() throws Exception {
    Field topContainerField = ExoContainerContext.class.getDeclaredField("topContainer");
    topContainerField.setAccessible(true); // NOSONAR
    return (ExoContainer) topContainerField.get(null);
  }

}
