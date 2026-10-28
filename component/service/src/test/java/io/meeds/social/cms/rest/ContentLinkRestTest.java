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
package io.meeds.social.cms.rest;

import static io.meeds.social.util.JsonUtils.toJsonString;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureWebMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import org.exoplatform.commons.exception.ObjectNotFoundException;

import io.meeds.social.cms.model.ContentLink;
import io.meeds.social.cms.model.ContentLinkIdentifier;
import io.meeds.social.cms.model.ContentLinkList;
import io.meeds.social.cms.model.ContentObject;
import io.meeds.social.cms.model.ContentObjectIdentifier;
import io.meeds.social.cms.service.ContentLinkService;
import io.meeds.spring.web.security.PortalAuthenticationManager;
import io.meeds.spring.web.security.WebSecurityConfiguration;

import jakarta.servlet.Filter;
import lombok.SneakyThrows;

@SpringBootTest(classes = { ContentLinkRest.class, PortalAuthenticationManager.class, })
@ContextConfiguration(classes = { WebSecurityConfiguration.class })
@AutoConfigureWebMvc
@AutoConfigureMockMvc(addFilters = false)
@RunWith(SpringRunner.class)
public class ContentLinkRestTest {

  private static final String   REST_PATH     = "/contentLinks/%s/%s?fieldName=%s";

  private static final String   LINK_PATH     = "/contentLinks/link/%s/%s";

  private static final String   CONTENT_TYPE  = "contentTest";

  private static final String   CONTENT_ID    = "contentId";

  private static final String   FIELD_NAME    = "description";

  private static final String   TEST_USER     = "simple";

  private static final String   TEST_PASSWORD = "testPassword";

  @Autowired
  private SecurityFilterChain   filterChain;

  @Autowired
  private WebApplicationContext context;

  @MockitoBean
  private ContentLinkService    contentLinkService;

  private MockMvc               mockMvc;

  @Before
  public void setup() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context)
                             .addFilters(filterChain.getFilters().toArray(new Filter[0]))
                             .build();
  }

  /**
   * The search pages its results with the offset and the limit the client
   * sends, each from its own parameter.
   */
  @Test
  @SneakyThrows
  public void searchLinksPagesWithTheOffsetAndLimitSent() {
    mockMvc.perform(get("/contentLinks/task/search?query=acme&offset=20&limit=5").with(testSimpleUser()))
           .andExpect(status().isOk());
    verify(contentLinkService).searchLinks(eq("task"), eq("acme"), eq(TEST_USER), any(), eq(20), eq(5));
  }

  /**
   * A negative offset, a limit under 1, or an offset and a limit reaching
   * past the most results a search reaches are refused; a limit above the
   * most results of one page is lowered to it.
   */
  @Test
  @SneakyThrows
  public void searchLinksPagingIsBounded() {
    mockMvc.perform(get("/contentLinks/task/search?query=acme&offset=-1").with(testSimpleUser())).andExpect(status().isBadRequest());
    mockMvc.perform(get("/contentLinks/task/search?query=acme&limit=0").with(testSimpleUser())).andExpect(status().isBadRequest());
    mockMvc.perform(get("/contentLinks/task/search?query=acme&offset=9991&limit=10").with(testSimpleUser())).andExpect(status().isBadRequest());
    mockMvc.perform(get("/contentLinks/task/search?query=acme&offset=9990&limit=10").with(testSimpleUser())).andExpect(status().isOk());
    verify(contentLinkService).searchLinks(eq("task"), eq("acme"), eq(TEST_USER), any(), eq(9990), eq(10));
    mockMvc.perform(get("/contentLinks/task/search?query=acme&limit=100000").with(testSimpleUser())).andExpect(status().isOk());
    verify(contentLinkService).searchLinks(eq("task"), eq("acme"), eq(TEST_USER), any(), eq(0), eq(ContentLinkRest.SEARCH_MAX_LIMIT));
    verify(contentLinkService, org.mockito.Mockito.never()).searchLinks(any(), any(), any(), any(), eq(-1), org.mockito.ArgumentMatchers.anyInt());
  }

  /** Without paging parameters, the search returns its first ten results. */
  @Test
  @SneakyThrows
  public void searchLinksPagesFromTheFirstTenByDefault() {
    mockMvc.perform(get("/contentLinks/task/search?query=acme").with(testSimpleUser())).andExpect(status().isOk());
    verify(contentLinkService).searchLinks(eq("task"), eq("acme"), eq(TEST_USER), any(), eq(0), eq(10));
  }

  @Test
  @SneakyThrows
  public void getLinksWhenForbidden() {
    when(contentLinkService.getLinks(new ContentObject(CONTENT_TYPE, CONTENT_ID, FIELD_NAME),
                                     Locale.ENGLISH,
                                     TEST_USER)).thenThrow(IllegalAccessException.class);
    ResultActions response = mockMvc.perform(get(String.format(REST_PATH,
                                                               CONTENT_TYPE,
                                                               CONTENT_ID,
                                                               FIELD_NAME)).with(testSimpleUser()));
    response.andExpect(status().isForbidden());
  }

  /**
   * A content that doesn't exist and a content the user may not view get the
   * same status and the same body.
   */
  @Test
  @SneakyThrows
  public void getLinkAnswersAMissingContentAndARefusedOneAlike() {
    ContentLinkIdentifier identifier = new ContentLinkIdentifier(CONTENT_TYPE, CONTENT_ID, Locale.ENGLISH);
    when(contentLinkService.getLink(identifier, TEST_USER)).thenThrow(new ObjectNotFoundException("missing"));
    ResultActions missing = mockMvc.perform(get(String.format(LINK_PATH, CONTENT_TYPE, CONTENT_ID)).with(testSimpleUser()));
    missing.andExpect(status().isNotFound());

    doThrow(new IllegalAccessException("refused")).when(contentLinkService).getLink(identifier, TEST_USER);
    ResultActions refused = mockMvc.perform(get(String.format(LINK_PATH, CONTENT_TYPE, CONTENT_ID)).with(testSimpleUser()));
    refused.andExpect(status().isNotFound());

    assertEquals(missing.andReturn().getResponse().getContentAsString(),
                 refused.andReturn().getResponse().getContentAsString());
    assertEquals(missing.andReturn().getResponse().getErrorMessage(),
                 refused.andReturn().getResponse().getErrorMessage());
  }

  @Test
  @SneakyThrows
  public void getLink() {
    ContentLinkIdentifier identifier = new ContentLinkIdentifier(CONTENT_TYPE, CONTENT_ID, Locale.ENGLISH);
    ContentLink link = new ContentLink(CONTENT_TYPE, CONTENT_ID, Locale.ENGLISH, "title", "uri");
    when(contentLinkService.getLink(identifier, TEST_USER)).thenReturn(link);
    ResultActions response = mockMvc.perform(get(String.format(LINK_PATH, CONTENT_TYPE, CONTENT_ID)).with(testSimpleUser()));
    response.andExpect(status().isOk());
    response.andExpect(content().json(toJsonString(link)));
  }

  @Test
  @SneakyThrows
  public void getLinks() {
    ContentLink link = new ContentLink(CONTENT_TYPE, CONTENT_ID, Locale.ENGLISH, "title", "uri");
    List<ContentLink> links = Collections.singletonList(link);
    when(contentLinkService.getLinks(new ContentObject(CONTENT_TYPE, CONTENT_ID, FIELD_NAME),
                                     Locale.ENGLISH,
                                     TEST_USER)).thenReturn(links);
    ResultActions response = mockMvc.perform(get(String.format(REST_PATH,
                                                               CONTENT_TYPE,
                                                               CONTENT_ID,
                                                               FIELD_NAME)).with(testSimpleUser()));
    response.andExpect(status().isOk());
    response.andExpect(content().contentType(MediaType.APPLICATION_JSON));
    response.andExpect(content().json(toJsonString(links)));
  }

  @Test
  @SneakyThrows
  public void testSaveLinksWhenForbidden() {

    ContentObjectIdentifier link = new ContentObjectIdentifier(CONTENT_TYPE, CONTENT_ID);
    ContentLinkList linkList = new ContentLinkList(Collections.singletonList(link));
    doThrow(IllegalAccessException.class).when(contentLinkService)
                                         .saveLinks(new ContentObject(CONTENT_TYPE, CONTENT_ID, FIELD_NAME),
                                                    linkList.getLinks(),
                                                    TEST_USER);
    ResultActions response = mockMvc.perform(put(String.format(REST_PATH,
                                                               CONTENT_TYPE,
                                                               CONTENT_ID,
                                                               FIELD_NAME)).content(toJsonString(linkList))
                                                                           .contentType(MediaType.APPLICATION_JSON)
                                                                           .with(testSimpleUser()));
    response.andExpect(status().isForbidden());
  }

  @Test
  @SneakyThrows
  public void testSaveLinks() {
    ContentObjectIdentifier link = new ContentObjectIdentifier(CONTENT_TYPE, CONTENT_ID);
    ContentLinkList linkList = new ContentLinkList(Collections.singletonList(link));
    ResultActions response = mockMvc.perform(put(String.format(REST_PATH,
                                                               CONTENT_TYPE,
                                                               CONTENT_ID,
                                                               FIELD_NAME)).content(toJsonString(linkList))
                                                                           .contentType(MediaType.APPLICATION_JSON)
                                                                           .with(testSimpleUser()));
    response.andExpect(status().isNoContent());
    verify(contentLinkService).saveLinks(new ContentObject(CONTENT_TYPE, CONTENT_ID, FIELD_NAME),
                                         linkList.getLinks(),
                                         TEST_USER);
  }

  private RequestPostProcessor testSimpleUser() {
    return user(TEST_USER).password(TEST_PASSWORD)
                          .authorities(new SimpleGrantedAuthority("users"));
  }

}
