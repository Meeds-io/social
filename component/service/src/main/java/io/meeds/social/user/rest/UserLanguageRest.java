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
package io.meeds.social.user.rest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import io.meeds.social.user.service.UserLanguageService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("language")
@Tag(name = "/social/rest/language", description = "Saves the language the current user chooses")
public class UserLanguageRest {

  @Autowired
  private UserLanguageService userLanguageService;

  @PutMapping(consumes = MediaType.TEXT_PLAIN_VALUE)
  @Secured("users")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Saves the language of the current user", method = "PUT",
             description = "Saves the language the current user chooses in their settings, one of the platform's, in either form: pt-BR or pt_BR")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "204", description = "Language saved"),
    @ApiResponse(responseCode = "400", description = "LANGUAGE:INVALID, the language isn't one of the platform's"),
    @ApiResponse(responseCode = "403", description = "Forbidden"),
  })
  public void saveUserLanguage(HttpServletRequest request,
                               @RequestBody
                               String language) {
    try {
      userLanguageService.saveUserLanguage(request.getRemoteUser(), language);
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

}
