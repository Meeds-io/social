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
package io.meeds.social.navigation.rest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Locale;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureWebMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import io.meeds.portal.navigation.constant.SidebarItemType;
import io.meeds.portal.navigation.constant.SidebarMode;
import io.meeds.portal.navigation.model.SidebarConfiguration;
import io.meeds.portal.navigation.model.SidebarItem;
import io.meeds.portal.navigation.service.NavigationConfigurationService;
import io.meeds.social.navigation.service.UserHomePageService;
import io.meeds.spring.web.security.PortalAuthenticationManager;
import io.meeds.spring.web.security.WebSecurityConfiguration;

import jakarta.servlet.Filter;

@SpringBootTest(classes = { NavigationConfigurationRest.class, PortalAuthenticationManager.class,
    JacksonAutoConfiguration.class, })
@ContextConfiguration(classes = { WebSecurityConfiguration.class })
@AutoConfigureWebMvc
@AutoConfigureMockMvc(addFilters = false)
@RunWith(SpringRunner.class)
public class NavigationConfigurationRestTest {

  private static final String            SIMPLE_USER   = "simple";

  private static final String            TEST_PASSWORD = "testPassword";

  private static final String            HOME_URI      = "/portal/s/12";

  private static final String            SIDEBAR_PATH  = "/navigation/settings/sidebar";

  @Autowired
  private SecurityFilterChain            filterChain;

  @Autowired
  private WebApplicationContext          context;

  @MockitoBean
  private NavigationConfigurationService navigationConfigurationService;

  @MockitoBean
  private UserHomePageService            userHomePageService;

  private MockMvc                        mockMvc;

  @Before
  public void setup() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context)
                             .addFilters(filterChain.getFilters().toArray(new Filter[0]))
                             .build();
  }

  @Test
  public void saveUserHomePageAnonymously() throws Exception {
    mockMvc.perform(put("/navigation/settings/home").contentType(MediaType.TEXT_PLAIN).content(HOME_URI))
           .andExpect(status().isForbidden());
    verify(userHomePageService, never()).saveUserHomePage(anyString(), anyString());
  }

  @Test
  public void saveUserHomePageForTheCaller() throws Exception {
    mockMvc.perform(put("/navigation/settings/home").contentType(MediaType.TEXT_PLAIN)
                                                    .content(HOME_URI)
                                                    .with(testSimpleUser()))
           .andExpect(status().isOk());
    verify(userHomePageService).saveUserHomePage(SIMPLE_USER, HOME_URI);
  }

  @Test
  public void saveUserHomePageWhenNotAllowed() throws Exception {
    doThrow(new IllegalAccessException()).when(userHomePageService).saveUserHomePage(SIMPLE_USER, HOME_URI);
    mockMvc.perform(put("/navigation/settings/home").contentType(MediaType.TEXT_PLAIN)
                                                    .content(HOME_URI)
                                                    .with(testSimpleUser()))
           .andExpect(status().isForbidden());
  }

  @Test
  public void saveUserHomePageWithInvalidUri() throws Exception {
    doThrow(new IllegalArgumentException(UserHomePageService.INVALID_URI_MESSAGE)).when(userHomePageService)
                                                                                  .saveUserHomePage(SIMPLE_USER, "x");
    mockMvc.perform(put("/navigation/settings/home").contentType(MediaType.TEXT_PLAIN)
                                                    .content("x")
                                                    .with(testSimpleUser()))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.message").value(UserHomePageService.INVALID_URI_MESSAGE));
  }

  @Test
  public void sidebarAnswersTheSameTagForTheSameContent() throws Exception {
    withSidebar(SIMPLE_USER, Locale.ENGLISH, "Spaces");

    MvcResult first = getSidebar(SIMPLE_USER, Locale.ENGLISH, null);
    MvcResult second = getSidebar(SIMPLE_USER, Locale.ENGLISH, null);

    assertEquals(200, first.getResponse().getStatus());
    assertTrue(first.getResponse().getContentAsString().contains("\"name\":\"Spaces\""));
    assertTrue(first.getResponse().getContentType().startsWith(MediaType.APPLICATION_JSON_VALUE));
    assertTrue(eTag(first).matches("W/\"[0-9a-f]{64}\""));
    assertEquals(eTag(first), eTag(second));
    String cacheControl = first.getResponse().getHeader(HttpHeaders.CACHE_CONTROL);
    assertTrue(cacheControl.contains("private"));
    assertTrue(cacheControl.contains("no-cache"));
  }

  @Test
  public void sidebarAnswersAnotherTagForAnotherContent() throws Exception {
    withSidebar(SIMPLE_USER, Locale.ENGLISH, "Spaces");
    withSidebar(SIMPLE_USER, Locale.FRENCH, "Espaces");
    withSidebar("manager", Locale.ENGLISH, "Administration");

    String english = eTag(getSidebar(SIMPLE_USER, Locale.ENGLISH, null));

    assertNotEquals(english, eTag(getSidebar(SIMPLE_USER, Locale.FRENCH, null)));
    assertNotEquals(english, eTag(getSidebar("manager", Locale.ENGLISH, null)));
    withSidebar(SIMPLE_USER, Locale.ENGLISH, "Renamed spaces");
    assertNotEquals(english, eTag(getSidebar(SIMPLE_USER, Locale.ENGLISH, null)));
  }

  @Test
  public void sidebarAnswersNotModifiedToTheClientHoldingTheContent() throws Exception {
    withSidebar(SIMPLE_USER, Locale.ENGLISH, "Spaces");
    String eTag = eTag(getSidebar(SIMPLE_USER, Locale.ENGLISH, null));

    String hash = eTag.substring(3, eTag.length() - 1);

    // As sent, without the W/, as compressed by a proxy and in a list
    for (String ifNoneMatch : List.of(eTag,
                                      "\"" + hash + "\"",
                                      "W/\"" + hash + "-gzip\"",
                                      "\"other\", " + eTag)) {
      MvcResult result = getSidebar(SIMPLE_USER, Locale.ENGLISH, ifNoneMatch);

      assertEquals(ifNoneMatch, 304, result.getResponse().getStatus());
      assertEquals(0, result.getResponse().getContentAsByteArray().length);
      assertEquals(eTag, eTag(result));
      assertTrue(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL).contains("private"));
      assertTrue(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL).contains("no-cache"));
    }
  }

  @Test
  public void sidebarAnswersTheBodyToTheClientHoldingAnotherContent() throws Exception {
    withSidebar(SIMPLE_USER, Locale.ENGLISH, "Spaces");
    String eTag = eTag(getSidebar(SIMPLE_USER, Locale.ENGLISH, null));
    withSidebar(SIMPLE_USER, Locale.ENGLISH, "Renamed spaces");

    MvcResult result = getSidebar(SIMPLE_USER, Locale.ENGLISH, eTag);

    assertEquals(200, result.getResponse().getStatus());
    assertTrue(result.getResponse().getContentAsString().contains("Renamed spaces"));
    assertNotEquals(eTag, eTag(result));
  }

  private void withSidebar(String username, Locale locale, String itemName) {
    SidebarItem item = new SidebarItem(SidebarItemType.LINK);
    item.setName(itemName);
    SidebarConfiguration sidebar = new SidebarConfiguration(false,
                                                            SidebarMode.ICON,
                                                            SidebarMode.ICON,
                                                            List.of(SidebarMode.ICON),
                                                            List.of(item));
    when(navigationConfigurationService.getSidebarConfiguration(username, locale)).thenReturn(sidebar);
  }

  private MvcResult getSidebar(String username, Locale locale, String ifNoneMatch) throws Exception {
    MockHttpServletRequestBuilder request = get(SIDEBAR_PATH).locale(locale).with(user(username));
    if (ifNoneMatch != null) {
      request.header(HttpHeaders.IF_NONE_MATCH, ifNoneMatch);
    }
    return mockMvc.perform(request).andReturn();
  }

  private String eTag(MvcResult result) {
    return result.getResponse().getHeader(HttpHeaders.ETAG);
  }

  private RequestPostProcessor testSimpleUser() {
    return user(SIMPLE_USER).password(TEST_PASSWORD)
                            .authorities(new SimpleGrantedAuthority("users"));
  }

}
