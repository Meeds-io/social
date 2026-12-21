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
package io.meeds.social.cms.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;

import io.meeds.social.cms.model.ContentLink;
import io.meeds.social.cms.model.ContentLinkIdentifier;
import io.meeds.social.cms.model.ContentObject;
import io.meeds.social.cms.model.ContentObjectIdentifier;
import io.meeds.social.cms.storage.ContentLinkStorage;

/**
 * The link of a single content, asked by a user: a content the user may not
 * view and a content that doesn't exist get the same answer, and the content
 * is not read before the permission is checked.
 */
@RunWith(MockitoJUnitRunner.class)
public class ContentLinkServiceGetLinkTest {

  private static final String                OBJECT_TYPE = "linkTest";

  private static final String                OBJECT_ID   = "12";

  private static final String                USER        = "mary";

  private static final ContentLinkIdentifier IDENTIFIER  = new ContentLinkIdentifier(OBJECT_TYPE, OBJECT_ID, Locale.ENGLISH);

  private static final String                CONTENT_ID  = "30";

  private static final ContentObject         CONTENT     = new ContentObject(OBJECT_TYPE, CONTENT_ID);

  @Mock
  private ContentLinkPluginService contentLinkPluginService;

  @Mock
  private UserACL                  userAcl;

  @Mock
  private ContentLinkStorage       contentLinkStorage;

  @InjectMocks
  private ContentLinkServiceImpl   contentLinkService;

  /**
   * A content the user may not view is answered as a content that doesn't
   * exist, whether or not it exists, and its title is not read.
   */
  @Test
  public void getLinkAnswersAContentTheUserMayNotViewAsAMissingOne() throws Exception {
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, USER)).thenReturn(false);
    lenient().when(contentLinkPluginService.getLink(IDENTIFIER)).thenReturn(new ContentLink(IDENTIFIER));

    assertThrows(ObjectNotFoundException.class, () -> contentLinkService.getLink(IDENTIFIER, USER));
    verify(contentLinkPluginService, never()).getLink(nullable(ContentLinkIdentifier.class));
  }

  /**
   * A refused content and an absent one, asked through the same identifier,
   * throw the same exception with the same message.
   */
  @Test
  public void getLinkAnswersARefusedContentAndAMissingOneAlike() throws Exception {
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, USER)).thenReturn(false);
    lenient().when(contentLinkPluginService.getLink(IDENTIFIER)).thenReturn(new ContentLink(IDENTIFIER));
    Exception refused = assertThrows(Exception.class, () -> contentLinkService.getLink(IDENTIFIER, USER));

    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, USER)).thenReturn(true);
    when(contentLinkPluginService.getLink(IDENTIFIER)).thenReturn(null);
    Exception missing = assertThrows(Exception.class, () -> contentLinkService.getLink(IDENTIFIER, USER));

    assertEquals(ObjectNotFoundException.class, refused.getClass());
    assertEquals(missing.getClass(), refused.getClass());
    assertEquals(missing.getMessage(), refused.getMessage());
  }

  /**
   * A permission check that fails answers as a refusal, whatever the failure and
   * whether the user is signed in or not: a type with no ACL plugin, or a plugin
   * that can't answer for an anonymous user (a null user name). The answer is
   * the one of a content that doesn't exist, and the content is not read.
   */
  @Test
  public void getLinkAnswersAFailingPermissionCheckAsAMissingContent() throws Exception {
    lenient().when(contentLinkPluginService.getLink(IDENTIFIER)).thenReturn(new ContentLink(IDENTIFIER));
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, USER)).thenThrow(new IllegalArgumentException("No ACL plugin"));
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, (String) null)).thenThrow(new NullPointerException("No identity"));
    Exception noPlugin = assertThrows(Exception.class, () -> contentLinkService.getLink(IDENTIFIER, USER));
    Exception anonymous = assertThrows(Exception.class, () -> contentLinkService.getLink(IDENTIFIER, null));
    verify(contentLinkPluginService, never()).getLink(nullable(ContentLinkIdentifier.class));

    doReturn(true).when(userAcl).hasAccessPermission(OBJECT_TYPE, OBJECT_ID, USER);
    when(contentLinkPluginService.getLink(IDENTIFIER)).thenReturn(null);
    Exception missing = assertThrows(Exception.class, () -> contentLinkService.getLink(IDENTIFIER, USER));

    assertEquals(ObjectNotFoundException.class, noPlugin.getClass());
    assertEquals(ObjectNotFoundException.class, anonymous.getClass());
    assertEquals(missing.getMessage(), noPlugin.getMessage());
    assertEquals(missing.getMessage(), anonymous.getMessage());
  }

  /**
   * A permission check that throws a checked exception, which a mock or a
   * proxy can throw whatever the signature says, refuses as well.
   */
  @Test
  public void getLinkAnswersACheckedFailureOfThePermissionCheckAsAMissingContent() throws Exception {
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, USER)).thenAnswer(invocation -> {
      throw new IOException("Can't reach the permission store");
    });

    Exception failing = assertThrows(Exception.class, () -> contentLinkService.getLink(IDENTIFIER, USER));

    assertEquals(ObjectNotFoundException.class, failing.getClass());
    verify(contentLinkPluginService, never()).getLink(nullable(ContentLinkIdentifier.class));
  }

  /**
   * The links of a content the user may not view are refused as the links of a
   * content whose permission check fails: the same exception and message, and
   * the links are not read.
   */
  @Test
  public void getLinksRefusesAFailingPermissionCheckAsARefusal() throws Exception {
    lenient().when(contentLinkStorage.getLinkIdentifiers(CONTENT)).thenReturn(List.of(IDENTIFIER));
    when(userAcl.hasAccessPermission(OBJECT_TYPE, CONTENT_ID, USER)).thenThrow(new IllegalStateException("No ACL plugin"));
    when(userAcl.hasAccessPermission(OBJECT_TYPE, CONTENT_ID, (String) null)).thenThrow(new NullPointerException("No identity"));
    IllegalAccessException failing = assertThrows(IllegalAccessException.class,
                                                  () -> contentLinkService.getLinks(CONTENT, Locale.ENGLISH, USER));
    assertThrows(IllegalAccessException.class, () -> contentLinkService.getLinks(CONTENT, Locale.ENGLISH, null));
    verify(contentLinkStorage, never()).getLinkIdentifiers(nullable(ContentObject.class));

    doReturn(false).when(userAcl).hasAccessPermission(OBJECT_TYPE, CONTENT_ID, USER);
    IllegalAccessException refused = assertThrows(IllegalAccessException.class,
                                                  () -> contentLinkService.getLinks(CONTENT, Locale.ENGLISH, USER));

    assertEquals(refused.getMessage(), failing.getMessage());
  }

  /**
   * A linked content the user may not view, or whose permission check fails, is
   * left out of the links of a content the user may view.
   */
  @Test
  public void getLinksDropsALinkedContentWhoseViewCheckFailsOrRefuses() throws Exception {
    ContentLinkIdentifier failing = new ContentLinkIdentifier(OBJECT_TYPE, "31", Locale.ENGLISH);
    ContentLinkIdentifier refused = new ContentLinkIdentifier(OBJECT_TYPE, "32", Locale.ENGLISH);
    ContentLinkIdentifier viewable = new ContentLinkIdentifier(OBJECT_TYPE, "33", Locale.ENGLISH);
    ContentLink link = new ContentLink(viewable);
    when(userAcl.hasAccessPermission(OBJECT_TYPE, CONTENT_ID, USER)).thenReturn(true);
    when(contentLinkStorage.getLinkIdentifiers(CONTENT)).thenReturn(List.of(failing, refused, viewable));
    when(contentLinkPluginService.hasPlugin(OBJECT_TYPE)).thenReturn(true);
    when(userAcl.hasAccessPermission(OBJECT_TYPE, "31", USER)).thenThrow(new IllegalStateException("No ACL plugin"));
    when(userAcl.hasAccessPermission(OBJECT_TYPE, "32", USER)).thenReturn(false);
    when(userAcl.hasAccessPermission(OBJECT_TYPE, "33", USER)).thenReturn(true);
    when(contentLinkPluginService.getLink(viewable)).thenReturn(link);

    assertEquals(List.of(link), contentLinkService.getLinks(CONTENT, Locale.ENGLISH, USER));
    verify(contentLinkPluginService, never()).getLink(failing);
    verify(contentLinkPluginService, never()).getLink(refused);
  }

  /**
   * A user whose edit permission can't be checked is refused as one who may not
   * edit: the same exception and message, and nothing is saved.
   */
  @Test
  public void saveLinksRefusesAFailingEditCheckAsARefusal() throws Exception {
    List<ContentObjectIdentifier> links = List.of(IDENTIFIER);
    when(userAcl.hasEditPermission(OBJECT_TYPE, CONTENT_ID, USER)).thenThrow(new IllegalStateException("No ACL plugin"));
    IllegalAccessException failing = assertThrows(IllegalAccessException.class,
                                                  () -> contentLinkService.saveLinks(CONTENT, links, USER));
    verify(contentLinkStorage, never()).saveLinks(any(), any());

    doReturn(false).when(userAcl).hasEditPermission(OBJECT_TYPE, CONTENT_ID, USER);
    IllegalAccessException refused = assertThrows(IllegalAccessException.class,
                                                  () -> contentLinkService.saveLinks(CONTENT, links, USER));

    assertEquals(refused.getMessage(), failing.getMessage());
  }

  /**
   * A user is refused as well when the view permission on one of the linked
   * contents can't be checked, and nothing is saved.
   */
  @Test
  public void saveLinksRefusesAFailingViewCheckOfALinkedContentAsARefusal() throws Exception {
    List<ContentObjectIdentifier> links = List.of(IDENTIFIER);
    when(userAcl.hasEditPermission(OBJECT_TYPE, CONTENT_ID, USER)).thenReturn(true);
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, USER)).thenThrow(new IllegalStateException("No ACL plugin"));
    IllegalAccessException failing = assertThrows(IllegalAccessException.class,
                                                  () -> contentLinkService.saveLinks(CONTENT, links, USER));
    verify(contentLinkStorage, never()).saveLinks(any(), any());

    doReturn(false).when(userAcl).hasAccessPermission(OBJECT_TYPE, OBJECT_ID, USER);
    IllegalAccessException refused = assertThrows(IllegalAccessException.class,
                                                  () -> contentLinkService.saveLinks(CONTENT, links, USER));

    assertEquals(refused.getMessage(), failing.getMessage());
  }

  /**
   * A user who may edit the content and view the linked contents saves the
   * links.
   */
  @Test
  public void saveLinksSavesWhenTheUserMayEditAndView() throws Exception {
    List<ContentObjectIdentifier> links = List.of(IDENTIFIER);
    when(userAcl.hasEditPermission(OBJECT_TYPE, CONTENT_ID, USER)).thenReturn(true);
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, USER)).thenReturn(true);

    contentLinkService.saveLinks(CONTENT, links, USER);

    verify(contentLinkStorage).saveLinks(CONTENT, links);
  }

  /**
   * The user may view the content: it is read once the permission is checked,
   * and its link is returned.
   */
  @Test
  public void getLinkReturnsTheLinkOfAContentTheUserMayView() throws Exception {
    ContentLink link = new ContentLink(IDENTIFIER);
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, USER)).thenReturn(true);
    when(contentLinkPluginService.getLink(IDENTIFIER)).thenReturn(link);

    assertSame(link, contentLinkService.getLink(IDENTIFIER, USER));

    InOrder inOrder = inOrder(userAcl, contentLinkPluginService);
    inOrder.verify(userAcl).hasAccessPermission(OBJECT_TYPE, OBJECT_ID, USER);
    inOrder.verify(contentLinkPluginService).getLink(IDENTIFIER);
  }

}
