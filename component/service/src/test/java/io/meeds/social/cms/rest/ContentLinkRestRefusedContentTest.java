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
package io.meeds.social.cms.rest;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureWebMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import org.exoplatform.portal.config.UserACL;

import io.meeds.social.cms.model.ContentLink;
import io.meeds.social.cms.model.ContentLinkIdentifier;
import io.meeds.social.cms.service.ContentLinkPluginService;
import io.meeds.social.cms.service.ContentLinkServiceImpl;
import io.meeds.social.cms.storage.ContentLinkStorage;
import io.meeds.spring.web.security.PortalAuthenticationManager;
import io.meeds.spring.web.security.WebSecurityConfiguration;

import jakarta.servlet.Filter;
import lombok.SneakyThrows;

/**
 * The single content link endpoint, through the real
 * {@link ContentLinkServiceImpl}: a content the caller may not view and a
 * content that doesn't exist get the same status and the same body, and the
 * content is not read for a caller who may not view it.
 */
@SpringBootTest(classes = { ContentLinkRest.class, ContentLinkServiceImpl.class, PortalAuthenticationManager.class, })
@ContextConfiguration(classes = { WebSecurityConfiguration.class })
@AutoConfigureWebMvc
@AutoConfigureMockMvc(addFilters = false)
@RunWith(SpringRunner.class)
public class ContentLinkRestRefusedContentTest {

  private static final String      LINK_PATH     = "/contentLinks/link/%s/%s";

  private static final String      LINKS_PATH    = "/contentLinks/%s/%s";

  private static final String      OBJECT_TYPE   = "contentTest";

  private static final String      OBJECT_ID     = "12";

  private static final String      TEST_USER     = "simple";

  private static final String      TEST_PASSWORD = "testPassword";

  @Autowired
  private SecurityFilterChain      filterChain;

  @Autowired
  private WebApplicationContext    context;

  @MockitoBean
  private ContentLinkPluginService contentLinkPluginService;

  @MockitoBean
  private UserACL                  userAcl;

  @MockitoBean
  private ContentLinkStorage       contentLinkStorage;

  private MockMvc                  mockMvc;

  @Before
  public void setup() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context)
                             .addFilters(filterChain.getFilters().toArray(new Filter[0]))
                             .build();
  }

  /**
   * A content that exists and that the caller may not view answers as a content
   * that doesn't exist, and its title is not read.
   */
  @Test
  @SneakyThrows
  public void getLinkOfAContentTheCallerMayNotViewIsNotFound() {
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, TEST_USER)).thenReturn(false);
    when(contentLinkPluginService.getLink(identifier())).thenReturn(existingLink());

    mockMvc.perform(get(String.format(LINK_PATH, OBJECT_TYPE, OBJECT_ID)).with(testSimpleUser()))
           .andExpect(status().isNotFound());

    verify(contentLinkPluginService, never()).getLink(nullable(ContentLinkIdentifier.class));
  }

  /**
   * The answer for a content the caller may not view is the answer for a
   * content that doesn't exist: same status, same body.
   */
  @Test
  @SneakyThrows
  public void getLinkOfARefusedContentAnswersAsOfAMissingOne() {
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, TEST_USER)).thenReturn(false);
    when(contentLinkPluginService.getLink(identifier())).thenReturn(existingLink());
    MvcResult refused = mockMvc.perform(get(String.format(LINK_PATH, OBJECT_TYPE, OBJECT_ID)).with(testSimpleUser()))
                               .andExpect(status().isNotFound())
                               .andReturn();

    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, TEST_USER)).thenReturn(true);
    when(contentLinkPluginService.getLink(identifier())).thenReturn(null);
    MvcResult missing = mockMvc.perform(get(String.format(LINK_PATH, OBJECT_TYPE, OBJECT_ID)).with(testSimpleUser()))
                               .andExpect(status().isNotFound())
                               .andReturn();

    assertEquals(missing.getResponse().getStatus(), refused.getResponse().getStatus());
    assertEquals(missing.getResponse().getContentAsString(), refused.getResponse().getContentAsString());
    assertEquals(missing.getResponse().getErrorMessage(), refused.getResponse().getErrorMessage());
  }

  /**
   * An anonymous caller (no remote user) whose permission check can't answer for
   * no user gets the status and the body of a content that doesn't exist, and
   * the content is not read.
   */
  @Test
  @SneakyThrows
  public void getLinkAsAnonymousAnswersAnExistingContentAsOfAMissingOne() {
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, (String) null)).thenThrow(new NullPointerException("No identity"));
    when(contentLinkPluginService.getLink(identifier())).thenReturn(existingLink());
    MvcResult existing = mockMvc.perform(get(String.format(LINK_PATH, OBJECT_TYPE, OBJECT_ID)))
                                .andExpect(status().isNotFound())
                                .andReturn();
    verify(contentLinkPluginService, never()).getLink(nullable(ContentLinkIdentifier.class));

    doReturn(false).when(userAcl).hasAccessPermission(OBJECT_TYPE, OBJECT_ID, (String) null);
    when(contentLinkPluginService.getLink(identifier())).thenReturn(null);
    MvcResult missing = mockMvc.perform(get(String.format(LINK_PATH, OBJECT_TYPE, OBJECT_ID)))
                               .andExpect(status().isNotFound())
                               .andReturn();

    assertEquals(missing.getResponse().getContentAsString(), existing.getResponse().getContentAsString());
    assertEquals(missing.getResponse().getErrorMessage(), existing.getResponse().getErrorMessage());
  }

  /**
   * The links of a content whose permission check fails (a plugin that throws)
   * are refused as those of a content the caller may not view: 403, the same
   * body, so that the answer tells nothing of the failure.
   */
  @Test
  @SneakyThrows
  public void getLinksAnswersAFailingPermissionCheckAsARefusedOne() {
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, TEST_USER)).thenThrow(new IllegalStateException("No ACL plugin"));
    MvcResult failing = mockMvc.perform(get(String.format(LINKS_PATH, OBJECT_TYPE, OBJECT_ID)).with(testSimpleUser()))
                               .andExpect(status().isForbidden())
                               .andReturn();

    doReturn(false).when(userAcl).hasAccessPermission(OBJECT_TYPE, OBJECT_ID, TEST_USER);
    MvcResult refused = mockMvc.perform(get(String.format(LINKS_PATH, OBJECT_TYPE, OBJECT_ID)).with(testSimpleUser()))
                               .andExpect(status().isForbidden())
                               .andReturn();

    assertEquals(refused.getResponse().getContentAsString(), failing.getResponse().getContentAsString());
    assertEquals(refused.getResponse().getErrorMessage(), failing.getResponse().getErrorMessage());
  }

  /**
   * The same for an anonymous caller whose permission check can't answer for no
   * user.
   */
  @Test
  @SneakyThrows
  public void getLinksAsAnonymousAnswersAFailingPermissionCheckAsARefusedOne() {
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, (String) null)).thenThrow(new NullPointerException("No identity"));
    MvcResult failing = mockMvc.perform(get(String.format(LINKS_PATH, OBJECT_TYPE, OBJECT_ID)))
                               .andExpect(status().isForbidden())
                               .andReturn();

    doReturn(false).when(userAcl).hasAccessPermission(OBJECT_TYPE, OBJECT_ID, (String) null);
    MvcResult refused = mockMvc.perform(get(String.format(LINKS_PATH, OBJECT_TYPE, OBJECT_ID)))
                               .andExpect(status().isForbidden())
                               .andReturn();

    assertEquals(refused.getResponse().getContentAsString(), failing.getResponse().getContentAsString());
    assertEquals(refused.getResponse().getErrorMessage(), failing.getResponse().getErrorMessage());
  }

  /**
   * A caller who may view the content gets its link.
   */
  @Test
  @SneakyThrows
  public void getLinkOfAContentTheCallerMayView() {
    when(userAcl.hasAccessPermission(OBJECT_TYPE, OBJECT_ID, TEST_USER)).thenReturn(true);
    when(contentLinkPluginService.getLink(identifier())).thenReturn(existingLink());

    mockMvc.perform(get(String.format(LINK_PATH, OBJECT_TYPE, OBJECT_ID)).with(testSimpleUser()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.title").value("title"));
  }

  private ContentLinkIdentifier identifier() {
    return new ContentLinkIdentifier(OBJECT_TYPE, OBJECT_ID, Locale.ENGLISH);
  }

  private ContentLink existingLink() {
    return new ContentLink(OBJECT_TYPE, OBJECT_ID, Locale.ENGLISH, "title", "uri");
  }

  private RequestPostProcessor testSimpleUser() {
    return user(TEST_USER).password(TEST_PASSWORD)
                          .authorities(new SimpleGrantedAuthority("users"));
  }

}
