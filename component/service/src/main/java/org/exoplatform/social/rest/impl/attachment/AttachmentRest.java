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
package org.exoplatform.social.rest.impl.attachment;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Locale;
import java.util.Set;

import javax.annotation.security.RolesAllowed;
import javax.ws.rs.*;
import javax.ws.rs.core.CacheControl;
import javax.ws.rs.core.Context;
import javax.ws.rs.core.EntityTag;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Request;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.Response.Status;
import javax.ws.rs.core.UriInfo;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.rest.resource.ResourceContainer;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.attachment.AttachmentService;
import org.exoplatform.social.attachment.model.*;
import org.exoplatform.social.rest.api.RestUtils;
import org.exoplatform.social.service.rest.api.VersionResources;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Path(VersionResources.VERSION_ONE + "/social/attachments")
@Tag(name = VersionResources.VERSION_ONE + "/social/attachments", description = "Managing attachments for any type of data")
public class AttachmentRest implements ResourceContainer {

  private static final String       ATTACHMENT_OBJECT_ID_REQUIRED_MESSAGE   = "attachment.objectIdRequired";

  private static final String       ATTACHMENT_OBJECT_TYPE_REQUIRED_MESSAGE = "attachment.objectTypeRequired";

  private static final String       ATTACHMENT_FILE_ID_REQUIRED_MESSAGE     = "attachment.fileIdRequired";

  private static final String       ATTACHMENT_UNAUTHORIZED_ACCESS_MESSAGE  = "attachment.unauthorizedAccess";

  private static final String       ATTACHMENT_OBJECT_NOT_FOUND_MESSAGE     = "attachment.objectNotFound";

  private static final String       CONTENT_TYPE_OPTIONS_HEADER             = "X-Content-Type-Options";

  private static final String       NO_SNIFF                                = "nosniff";

  /**
   * Types a browser can open inline without running the file's content: raster
   * images (SVG excluded), PDF and plain text. Audio and video types are
   * accepted by their top-level type.
   */
  private static final Set<String>  INLINE_TYPES                            = Set.of("image/png",
                                                                                     "image/apng",
                                                                                     "image/jpeg",
                                                                                     "image/jpg",
                                                                                     "image/pjpeg",
                                                                                     "image/gif",
                                                                                     "image/webp",
                                                                                     "image/avif",
                                                                                     "image/bmp",
                                                                                     "image/x-icon",
                                                                                     "image/vnd.microsoft.icon",
                                                                                     "application/pdf",
                                                                                     "text/plain");

  private static final CacheControl CACHE_CONTROL                           = new CacheControl();

  // 7 days
  private static final int          CACHE_IN_SECONDS                        = 7 * 86400;

  private static final int          CACHE_IN_MILLI_SECONDS                  = CACHE_IN_SECONDS * 1000;

  private static final Log          LOG                                     = ExoLogger.getLogger(AttachmentRest.class);

  private AttachmentService         attachmentService;

  public AttachmentRest(AttachmentService attachmentService) {
    this.attachmentService = attachmentService;

    CACHE_CONTROL.setMaxAge(CACHE_IN_SECONDS);
  }

  @PUT
  @RolesAllowed("users")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  @Operation(summary = "Updates the list of attachements of an object", description = "Updates the list of attachements of an object", method = "PUT")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Request fulfilled"),
      @ApiResponse(responseCode = "400", description = "Invalid query input"),
      @ApiResponse(responseCode = "401", description = "Unauthorized request"),
      @ApiResponse(responseCode = "404", description = "Not found"),
  })
  public Response saveAttachments(
                                  @RequestBody(description = "Object file Attachments", required = true)
                                  FileAttachmentResourceList attachmentResource) {

    String objectType = attachmentResource.getObjectType();
    if (StringUtils.isBlank(objectType)) {
      return Response.status(Status.BAD_REQUEST)
                     .entity(ATTACHMENT_OBJECT_TYPE_REQUIRED_MESSAGE)
                     .type(MediaType.TEXT_PLAIN)
                     .build();
    }
    String objectId = attachmentResource.getObjectId();
    if (StringUtils.isBlank(objectId)) {
      return Response.status(Status.BAD_REQUEST).entity(ATTACHMENT_OBJECT_ID_REQUIRED_MESSAGE).type(MediaType.TEXT_PLAIN).build();
    }
    long currentUserIdentityId = RestUtils.getCurrentUserIdentityId();
    attachmentResource.setUserIdentityId(currentUserIdentityId);
    try {
      Identity authenticatedUserIdentity = ConversationState.getCurrent().getIdentity();
      ObjectAttachmentOperationReport report = attachmentService.saveAttachments(attachmentResource, authenticatedUserIdentity);
      return Response.ok(report == null ? "{}" : report).build();
    } catch (IllegalAccessException e) {
      LOG.debug("Unautorized access for user {} to update attachments {}", currentUserIdentityId, attachmentResource, e);
      return Response.status(Status.UNAUTHORIZED)
                     .entity(ATTACHMENT_UNAUTHORIZED_ACCESS_MESSAGE)
                     .type(MediaType.TEXT_PLAIN)
                     .build();
    } catch (ObjectNotFoundException e) {
      LOG.debug("Object not found while processing user {} operation for attachments update {}",
                currentUserIdentityId,
                attachmentResource,
                e);
      return Response.status(Status.NOT_FOUND).entity(ATTACHMENT_OBJECT_NOT_FOUND_MESSAGE).type(MediaType.TEXT_PLAIN).build();
    }
  }

  @GET
  @Path("{objectType}/{objectId}")
  @Produces(MediaType.APPLICATION_JSON)
  @Operation(summary = "Retrieves files of a given object identified by its id", description = "Retrieves files of a given object identified by its id", method = "GET")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Request fulfilled"),
      @ApiResponse(responseCode = "400", description = "Invalid query input"),
      @ApiResponse(responseCode = "401", description = "Unauthorized request"),
      @ApiResponse(responseCode = "404", description = "Not found"),
  })
  public Response getAttachments(
                                 @Parameter(description = "Object type: activity, task, notes ...", required = true)
                                 @PathParam("objectType")
                                 String objectType,
                                 @Parameter(description = "Identifier of object to which attachment will be associated", required = true)
                                 @PathParam("objectId")
                                 String objectId,
                                 @QueryParam("offset") @DefaultValue("0") int offset,
                                 @QueryParam("limit") @DefaultValue("0") int limit) {
    if (StringUtils.isBlank(objectType)) {
      return Response.status(Status.BAD_REQUEST)
                     .entity(ATTACHMENT_OBJECT_TYPE_REQUIRED_MESSAGE)
                     .type(MediaType.APPLICATION_JSON)
                     .build();
    }
    if (StringUtils.isBlank(objectId)) {
      return Response.status(Status.BAD_REQUEST)
                     .entity(ATTACHMENT_OBJECT_ID_REQUIRED_MESSAGE)
                     .type(MediaType.APPLICATION_JSON)
                     .build();
    }
    try {
      Identity authenticatedUserIdentity = ConversationState.getCurrent().getIdentity();
      ObjectAttachmentList attachmentList = attachmentService.getAttachments(objectType, objectId, authenticatedUserIdentity, offset, limit);
      return Response.ok(attachmentList).build();
    } catch (IllegalAccessException e) {
      return Response.status(Status.UNAUTHORIZED)
                     .entity(ATTACHMENT_UNAUTHORIZED_ACCESS_MESSAGE)
                     .type(MediaType.TEXT_PLAIN)
                     .build();
    } catch (ObjectNotFoundException e) {
      return Response.status(Status.NOT_FOUND).entity(ATTACHMENT_OBJECT_NOT_FOUND_MESSAGE).type(MediaType.TEXT_PLAIN).build();
    }
  }

  @GET
  @Path("{objectType}/{objectId}/{fileId}")
  @Operation(summary = "Retrieves file stream content attached to a given object identified by its id", description = "Retrieves file stream content attached to a given object identified by its id", method = "GET")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Request fulfilled"),
      @ApiResponse(responseCode = "400", description = "Invalid query input"),
      @ApiResponse(responseCode = "401", description = "Unauthorized request"),
      @ApiResponse(responseCode = "404", description = "Not found"),
  })
  public Response getAttachment(
                                @Context
                                UriInfo uriInfo,
                                @Context
                                Request request,
                                @Parameter(description = "Object type: activity, task, notes ...", required = true)
                                @PathParam("objectType")
                                String objectType,
                                @Parameter(description = "Identifier of object to which attachment will be associated", required = true)
                                @PathParam("objectId")
                                String objectId,
                                @Parameter(description = "Identifier of attached file", required = true)
                                @PathParam("fileId")
                                String fileId,
                                @Parameter(description = "The value of lastModified parameter will determine whether the query should be cached by browser or not. If not set, no 'expires HTTP Header will be sent'")
                                @QueryParam("lastModified")
                                String lastModified,
                                @Parameter(description = "Resized avatar size. Use 0x0 for original size.")
                                @DefaultValue("0x0")
                                @QueryParam("size")
                                String size,
                                @Parameter(description = "Whether to add HTTP Header for download or not", required = true)
                                @QueryParam("download")
                                boolean download) {
    if (StringUtils.isBlank(objectType)) {
      return rejection(Status.BAD_REQUEST, ATTACHMENT_OBJECT_TYPE_REQUIRED_MESSAGE);
    }
    if (StringUtils.isBlank(objectId)) {
      return rejection(Status.BAD_REQUEST, ATTACHMENT_OBJECT_ID_REQUIRED_MESSAGE);
    }
    if (StringUtils.isBlank(fileId)) {
      return rejection(Status.BAD_REQUEST, ATTACHMENT_FILE_ID_REQUIRED_MESSAGE);
    }
    Identity authenticatedUserIdentity = ConversationState.getCurrent().getIdentity();

    ObjectAttachmentDetail attachmentDetail;
    try {
      attachmentDetail = attachmentService.getAttachment(objectType, objectId, fileId, authenticatedUserIdentity);
      if (attachmentDetail == null) {
        return rejection(Status.NOT_FOUND, "attachment.attachmentNotFound");
      }
    } catch (IllegalAccessException e) {
      return rejection(Status.UNAUTHORIZED, null);
    } catch (ObjectNotFoundException e) {
      return rejection(Status.NOT_FOUND, ATTACHMENT_OBJECT_NOT_FOUND_MESSAGE);
    }

    try {
      Long lastUpdated = attachmentDetail.getUpdated();
      EntityTag eTag = new EntityTag(lastUpdated.hashCode() + "-" + size);
      Response.ResponseBuilder builder = request.evaluatePreconditions(eTag);
      if (builder == null) {
        builder = buildAttachmentResponse(objectType,
                                          objectId,
                                          fileId,
                                          size,
                                          authenticatedUserIdentity,
                                          attachmentDetail,
                                          lastUpdated,
                                          eTag);
      }

      String fileName = URLEncoder.encode(attachmentDetail.getName(), StandardCharsets.UTF_8).replace("+", "%20");
      builder.header(CONTENT_TYPE_OPTIONS_HEADER, NO_SNIFF);
      if (download || !isInlineType(attachmentDetail.getMimetype())) {
        builder.header("Content-Disposition", "attachment; filename=\"" + fileName + "\"; filename*=UTF-8''" + fileName);
      } else {
        builder.header("Content-Disposition", "filename=\"" + fileName + "\"; filename*=UTF-8''" + fileName);
      }

      // If the query has a lastModified parameter, it means that the client
      // will change the lastModified entry when it really changes
      // Which means that we can cache the image in browser side
      // for a long time
      if (StringUtils.isNotBlank(lastModified)) {
        builder.expires(new Date(System.currentTimeMillis() + CACHE_IN_MILLI_SECONDS));
      }
      return builder.build();
    } catch (IllegalAccessException e) {
      return rejection(Status.UNAUTHORIZED, null);
    } catch (ObjectNotFoundException e) {
      return rejection(Status.NOT_FOUND, ATTACHMENT_OBJECT_NOT_FOUND_MESSAGE);
    } catch (IOException e) {
      return rejection(Status.INTERNAL_SERVER_ERROR, "attachment.fileReadingError");
    }
  }

  @POST
  @RolesAllowed("users")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  @Operation(summary = "Create an attachment", description = "Create an attachment", method = "POST")
  @ApiResponses(value = { @ApiResponse(responseCode = "201", description = "Request fulfilled"),
      @ApiResponse(responseCode = "400", description = "Invalid query input"),
      @ApiResponse(responseCode = "401", description = "Unauthorized request") })
  public Response createAttachment(@RequestBody(description = "Object file Attachment", required = true)
                                   FileAttachmentResource attachmentResource) {

    if (attachmentResource == null) {
      return Response.status(Status.BAD_REQUEST).entity("attachment resource object is mandatory").build();
    }
    if (attachmentResource.getFileAttachmentObject() == null) {
      return Response.status(Status.BAD_REQUEST).entity("attachment file object is mandatory").build();
    }
    if (attachmentResource.getObjectType() == null) {
      return Response.status(Status.BAD_REQUEST).entity(ATTACHMENT_OBJECT_TYPE_REQUIRED_MESSAGE).build();
    }
    if (attachmentResource.getObjectId() == null) {
      return Response.status(Status.BAD_REQUEST).entity(ATTACHMENT_OBJECT_ID_REQUIRED_MESSAGE).build();
    }
    try {
      ObjectAttachmentDetail attachmentDetail = attachmentService.createAttachment(attachmentResource.getObjectType(),
                                                                                   attachmentResource.getObjectId(),
                                                                                   attachmentResource.getFileAttachmentObject(),
                                                                                   RestUtils.getCurrentUserAclIdentity());
      return Response.status(Status.CREATED).entity(attachmentDetail).build();
    } catch (IllegalAccessException e) {
      return Response.status(Status.UNAUTHORIZED).build();
    } catch (Exception e) {
      return Response.status(Status.INTERNAL_SERVER_ERROR).build();
    }
  }

  @DELETE
  @Path("{objectType}/{objectId}/{fileId}")
  @RolesAllowed("administrators")
  @Produces(MediaType.TEXT_PLAIN)
  @Operation(summary = "Delete an attachment", description = "Delete an attachment", method = "DELETE")
  @ApiResponses(value = { 
          @ApiResponse(responseCode = "204", description = "Request fulfilled"),
          @ApiResponse(responseCode = "400", description = "Invalid query input"),
          @ApiResponse(responseCode = "404", description = "Object not found"),
          @ApiResponse(responseCode = "500", description = "Internal server error")})
  public Response deleteAttachment(@Parameter(description = "attachment object type") @PathParam("objectType") String objectType, 
                                   @Parameter(description = "attachment object id") @PathParam("objectId") String objectId,
                                   @Parameter(description = "attachment file id") @PathParam("fileId") String fileId) {
    
    if (objectType == null) {
      return Response.status(Status.BAD_REQUEST).entity(ATTACHMENT_OBJECT_TYPE_REQUIRED_MESSAGE).build();
    }
    if (objectId == null) {
      return Response.status(Status.BAD_REQUEST).entity(ATTACHMENT_OBJECT_ID_REQUIRED_MESSAGE).build();
    }
    if (fileId == null) {
      return Response.status(Status.BAD_REQUEST).entity("attachment file id is mandatory").build();
    }
    ObjectAttachmentDetail objectAttachmentDetail = attachmentService.getAttachment(objectType, objectId, fileId);
    if (objectAttachmentDetail == null) {
      return Response.status(Status.NOT_FOUND).entity("attachment not found").build();
    }
    try {
      attachmentService.deleteAttachment(objectType, objectId, fileId);
      return Response.status(Status.NO_CONTENT).build();
    } catch (Exception e) {
      LOG.error("Error while deleting attachment", e);
      return Response.status(Status.INTERNAL_SERVER_ERROR).build();
    }
  }

  private static boolean isInlineType(String mimeType) {
    String type = StringUtils.substringBefore(StringUtils.defaultString(mimeType), ";").trim().toLowerCase(Locale.ROOT);
    return INLINE_TYPES.contains(type) || type.startsWith("audio/") || type.startsWith("video/");
  }

  private static Response rejection(Status status, String entity) {
    Response.ResponseBuilder builder = Response.status(status).header(CONTENT_TYPE_OPTIONS_HEADER, NO_SNIFF);
    if (entity != null) {
      builder.entity(entity);
    }
    return builder.build();
  }

  private Response.ResponseBuilder buildAttachmentResponse(String objectType, // NOSONAR
                                                           String objectId,
                                                           String fileId,
                                                           String size,
                                                           Identity authenticatedUserIdentity,
                                                           ObjectAttachmentDetail attachmentDetail,
                                                           Long lastUpdated,
                                                           EntityTag eTag) throws IllegalAccessException, ObjectNotFoundException,
                                                                           IOException {
    InputStream attachmentInputStream = attachmentService.getAttachmentInputStream(objectType,
                                                                                   objectId,
                                                                                   fileId,
                                                                                   size,
                                                                                   authenticatedUserIdentity);

    String mimeType = attachmentDetail.getMimetype();
    if (StringUtils.isBlank(mimeType)) {
      mimeType = MediaType.APPLICATION_OCTET_STREAM;
    }
    Response.ResponseBuilder builder = Response.ok(attachmentInputStream).type(mimeType);
    builder.cacheControl(CACHE_CONTROL);
    builder.lastModified(new Date(lastUpdated));
    builder.tag(eTag);
    return builder;
  }

}
