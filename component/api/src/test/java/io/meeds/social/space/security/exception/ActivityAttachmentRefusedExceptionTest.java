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
package io.meeds.social.space.security.exception;

import static org.junit.Assert.assertEquals;

import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import io.meeds.social.space.security.SpaceSecurityAudit;

public class ActivityAttachmentRefusedExceptionTest {

  private Logger                      logger;

  private Level                       level;

  private ListAppender<ILoggingEvent> appender;

  @Before
  public void setUp() {
    logger = (Logger) LoggerFactory.getLogger(SpaceSecurityAudit.LOGGER_NAME);
    level = logger.getLevel();
    logger.setLevel(Level.INFO);
    appender = new ListAppender<>();
    appender.start();
    logger.addAppender(appender);
  }

  @After
  public void tearDown() {
    logger.detachAppender(appender);
    logger.setLevel(level);
  }

  @Test
  public void theRefusalCarriesItsCodeAndRecordsItsDocumentActionActorAndChannel() {
    ActivityAttachmentRefusedException refusal =
                                               new ActivityAttachmentRefusedException(ActivityAttachmentRefusedException.KEPT_INSIDE_ATTACH,
                                                                                      3L,
                                                                                      "doc1",
                                                                                      ActivityAttachmentRefusedException.ATTACH_ACTION);

    refusal.audit("mary", ActivityAttachmentRefusedException.REST_CHANNEL);

    assertEquals("documents.space.keptInside.attach", refusal.getMessageCode());
    assertEquals(List.of("event=ACTION_REFUSED space=3 document=doc1 action=attach actor=mary channel=REST"),
                 appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList());
  }

}
