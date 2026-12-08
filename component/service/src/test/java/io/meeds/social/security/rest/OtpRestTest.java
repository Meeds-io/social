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
package io.meeds.social.security.rest;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureWebMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import io.meeds.spring.web.security.PortalAuthenticationManager;
import io.meeds.spring.web.security.WebSecurityConfiguration;
import io.meeds.web.security.plugin.OtpPlugin;
import io.meeds.web.security.service.OtpService;

import jakarta.servlet.Filter;
import lombok.SneakyThrows;

@SpringBootTest(classes = { OtpRest.class, PortalAuthenticationManager.class, })
@ContextConfiguration(classes = { WebSecurityConfiguration.class })
@AutoConfigureWebMvc
@AutoConfigureMockMvc(addFilters = false)
@RunWith(SpringRunner.class)
public class OtpRestTest {

  private static final String   USERNAME = "john";

  private MockMvc               mockMvc;

  @Autowired
  private SecurityFilterChain   filterChain;

  @Autowired
  private WebApplicationContext context;

  @MockitoBean
  private OtpService            otpService;

  @Before
  public void setup() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context)
                             .addFilters(filterChain.getFilters().toArray(new Filter[0]))
                             .build();
  }

  @Test
  @SneakyThrows
  public void testSendOtpCodeAnonymously() {
    mockMvc.perform(post("/otp?method=email").contentType(MediaType.APPLICATION_JSON))
           .andExpect(status().isForbidden());
    verify(otpService, never()).sendOtpCode(nullable(String.class), anyString());
  }

  @Test
  @SneakyThrows
  public void testSendOtpCode() {
    mockMvc.perform(post("/otp?method=email").contentType(MediaType.APPLICATION_JSON).with(testUser()))
           .andExpect(status().isNoContent());
    verify(otpService).sendOtpCode(USERNAME, "email");
  }

  /**
   * A send is a state change (a mail goes out and the send interval starts):
   * a plain GET, which a link or an image of another site makes with the
   * session cookie, answers 405 and sends nothing
   */
  @Test
  @SneakyThrows
  public void testSendOtpCodeIsNotSentByGet() {
    mockMvc.perform(get("/otp?method=email").with(testUser()))
           .andExpect(status().isMethodNotAllowed());
    verify(otpService, never()).sendOtpCode(anyString(), anyString());
  }

  /**
   * A form of another site can only send a form encoding or a plain text, and
   * a client that sets no content type sends none: the send answers 415 and
   * sends nothing, only a request made as application/json is served
   */
  @Test
  @SneakyThrows
  public void testSendOtpCodeWithoutAJsonContentType() {
    mockMvc.perform(post("/otp?method=email").with(testUser()))
           .andExpect(status().isUnsupportedMediaType());
    mockMvc.perform(post("/otp?method=email").contentType(MediaType.APPLICATION_FORM_URLENCODED).with(testUser()))
           .andExpect(status().isUnsupportedMediaType());
    mockMvc.perform(post("/otp?method=email").contentType(MediaType.MULTIPART_FORM_DATA).with(testUser()))
           .andExpect(status().isUnsupportedMediaType());
    mockMvc.perform(post("/otp?method=email").contentType(MediaType.TEXT_PLAIN).with(testUser()))
           .andExpect(status().isUnsupportedMediaType());
    verify(otpService, never()).sendOtpCode(anyString(), anyString());
  }

  @Test
  @SneakyThrows
  public void testSendOtpCodeThrottled() {
    doThrow(new IllegalStateException()).when(otpService).sendOtpCode(USERNAME, "email");
    mockMvc.perform(post("/otp?method=email").contentType(MediaType.APPLICATION_JSON).with(testUser()))
           .andExpect(status().isTooManyRequests());
  }

  /**
   * A method that sends no code through this endpoint, as the email change,
   * answers 400, not a server error
   */
  @Test
  @SneakyThrows
  public void testSendOtpCodeOfAMethodThatRefusesTheGenericSend() {
    doThrow(new IllegalArgumentException()).when(otpService).sendOtpCode(USERNAME, "emailChange");
    mockMvc.perform(post("/otp?method=emailChange").contentType(MediaType.APPLICATION_JSON).with(testUser()))
           .andExpect(status().isBadRequest());
  }

  @Test
  @SneakyThrows
  public void testGetOtpSettingsAnonymously() {
    mockMvc.perform(get("/otp/settings?method=userAccountEmail"))
           .andExpect(status().isForbidden());
  }

  /**
   * Two fields in two units: the delay between sends in seconds and the
   * validity in minutes, given distinct values so that a swapped getter fails
   */
  @Test
  @SneakyThrows
  public void testGetOtpSettings() {
    OtpPlugin plugin = mock(OtpPlugin.class);
    when(plugin.getName()).thenReturn("userAccountEmail");
    when(plugin.getSendIntervalSeconds()).thenReturn(60L);
    when(plugin.getCodeTtlMinutes()).thenReturn(5L);
    when(otpService.getOtpPlugins()).thenReturn(List.of(plugin));

    mockMvc.perform(get("/otp/settings?method=userAccountEmail").with(testUser()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.sendIntervalSeconds").value(60))
           .andExpect(jsonPath("$.ttlMinutes").value(5))
           .andExpect(header().string("Cache-Control", "no-store, private"));
  }

  @Test
  @SneakyThrows
  public void testGetOtpSettingsOfUnknownMethod() {
    OtpPlugin plugin = mock(OtpPlugin.class);
    when(plugin.getName()).thenReturn("email");
    when(otpService.getOtpPlugins()).thenReturn(List.of(plugin));

    mockMvc.perform(get("/otp/settings?method=userAccountEmail").with(testUser()))
           .andExpect(status().isNotFound());
  }

  private RequestPostProcessor testUser() {
    return user(USERNAME).authorities(new SimpleGrantedAuthority("users"));
  }

}
