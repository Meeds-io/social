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
package io.meeds.social.navigation.rest;

import java.util.Map;

import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import io.meeds.portal.navigation.constant.SidebarMode;
import io.meeds.portal.navigation.model.NavigationConfiguration;
import io.meeds.portal.navigation.model.SidebarConfiguration;
import io.meeds.portal.navigation.model.TopbarConfiguration;
import io.meeds.portal.navigation.service.NavigationConfigurationService;
import io.meeds.social.navigation.service.UserHomePageService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/navigation/settings")
@Tag(name = "/social/rest/navigation/settings", description = "Managing Topbar and Sidebar Navigation Configuration")
public class NavigationConfigurationRest {

  private static final String MESSAGE_KEY = "message";

  @Autowired
  private NavigationConfigurationService navigationConfigurationService;

  @Autowired
  private UserHomePageService            userHomePageService;

  @Autowired
  private JsonMapper                     jsonMapper;

  @GetMapping
  @Secured("users")
  @Operation(summary = "Retrieve Topbar and Sidebar settings", method = "GET", description = "This retrieves the complete configuration of Topbar and Sidebar")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
  })
  public NavigationConfiguration getNavigationConfiguration(HttpServletRequest request) {
    return navigationConfigurationService.getConfiguration(request.getRemoteUser(), request.getLocale(), true);
  }

  @GetMapping("/topbar")
  @Secured("users")
  @Operation(summary = "Retrieve Topbar settings", method = "GET", description = "This retrieves the configuration of Topbar switch user roles")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
  })
  public TopbarConfiguration getTopbarConfiguration(HttpServletRequest request) {
    return navigationConfigurationService.getTopbarConfiguration(request.getRemoteUser(), request.getLocale());
  }

  @GetMapping("/sidebar")
  @Operation(summary = "Retrieve Sidebar settings", method = "GET", description = "This retrieves the configuration of Sidebar switch user roles")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled",
                 content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                                    schema = @Schema(implementation = SidebarConfiguration.class))),
    @ApiResponse(responseCode = "304", description = "The answer the client holds is still the current one"),
  })
  public ResponseEntity<byte[]> getSidebarConfiguration(HttpServletRequest request) {
    byte[] body = jsonMapper.writeValueAsBytes(navigationConfigurationService.getSidebarConfiguration(request.getRemoteUser(),
                                                                                                      request.getLocale()));
    // The reader's rights and language change the body, hence its tag: the
    // client revalidates at each request. Weak: a proxy compresses the answer
    String hash = DigestUtils.sha256Hex(body);
    String eTag = "W/\"" + hash + "\"";
    CacheControl cacheControl = CacheControl.noCache().cachePrivate();
    // Found in a list, and also with the suffix a proxy's compression appends
    // to it ("<hash>-gzip", "<hash>-br"), which Spring's own check refuses
    String ifNoneMatch = request.getHeader(HttpHeaders.IF_NONE_MATCH);
    if (ifNoneMatch != null && ifNoneMatch.contains("\"" + hash)) {
      return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(eTag).cacheControl(cacheControl).build();
    }
    return ResponseEntity.ok()
                         .eTag(eTag)
                         .cacheControl(cacheControl)
                         .contentType(MediaType.APPLICATION_JSON)
                         .body(body);
  }

  @PutMapping(path = "/sidebar/mode", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
  @Secured("users")
  @Operation(summary = "Retrieve Sidebar settings", method = "GET", description = "This retrieves the configuration of Sidebar switch user roles")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
  })
  public void updateSidebarUserMode(HttpServletRequest request,
                                    @Parameter(description = "User preferred Sidebar Mode")
                                    @RequestParam("mode")
                                    SidebarMode mode) {
    navigationConfigurationService.updateSidebarUserMode(request.getRemoteUser(), mode);
  }

  @PutMapping(path = "/home", consumes = MediaType.TEXT_PLAIN_VALUE)
  @Secured("users")
  @Operation(summary = "Saves the home page of the current user", method = "PUT",
             description = "Saves the page the company logo of the topbar leads the current user to, when users are allowed to choose it")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "Invalid home page URI"),
    @ApiResponse(responseCode = "403", description = "Users aren't allowed to choose their home page"),
  })
  public ResponseEntity<Object> saveUserHomePage(HttpServletRequest request,
                                                 @RequestBody
                                                 String uri) {
    try {
      userHomePageService.saveUserHomePage(request.getRemoteUser(), uri);
      return ResponseEntity.ok().build();
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, e.getMessage());
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of(MESSAGE_KEY, e.getMessage()));
    }
  }

  @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  @Secured("administrators")
  @Operation(summary = "Updates Topbar and Sidebar settings", method = "PUT", description = "This updates the Topbar and Sidebar Menu settings")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "204", description = "Request fulfilled"),
  })
  public void updateNavigationConfiguration(HttpServletRequest request,
                                            @RequestBody
                                            NavigationConfiguration navigationConfiguration) {
    navigationConfigurationService.updateConfiguration(navigationConfiguration);
  }

}
