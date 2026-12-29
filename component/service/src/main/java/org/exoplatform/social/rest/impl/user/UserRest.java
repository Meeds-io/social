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
package org.exoplatform.social.rest.impl.user;

import static org.exoplatform.social.rest.api.RestUtils.getCurrentUser;
import static org.exoplatform.social.rest.api.RestUtils.getOnlineIdentities;
import static org.exoplatform.social.rest.api.RestUtils.getOnlineIdentitiesOfSpace;
import static org.exoplatform.social.rest.api.RestUtils.getUserIdentity;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.annotation.security.RolesAllowed;
import javax.ws.rs.DELETE;
import javax.ws.rs.DefaultValue;
import javax.ws.rs.FormParam;
import javax.ws.rs.GET;
import javax.ws.rs.POST;
import javax.ws.rs.PUT;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.WebApplicationException;
import javax.ws.rs.core.CacheControl;
import javax.ws.rs.core.Context;
import javax.ws.rs.core.EntityTag;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Request;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.Response.ResponseBuilder;
import javax.ws.rs.core.Response.Status;
import javax.ws.rs.core.UriInfo;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.io.input.AutoCloseInputStream;
import org.apache.commons.lang3.StringUtils;
import org.jsoup.Jsoup;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.services.organization.*;
import org.json.JSONException;
import org.json.JSONObject;
import org.picocontainer.Startable;

import org.exoplatform.common.http.HTTPStatus;
import org.exoplatform.deprecation.DeprecatedAPI;
import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.commons.api.settings.data.Scope;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.model.FileInfo;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.utils.IOUtil;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.commons.utils.ListAccessImpl;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.commons.utils.HTMLSanitizer;
import org.exoplatform.portal.Constants;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.application.localization.LocalizationFilter;
import org.exoplatform.portal.rest.UserAccountConfirmation;
import org.exoplatform.portal.rest.UserFieldValidator;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.organization.idm.UserImpl;
import org.exoplatform.services.organization.idm.cache.CacheableUserHandlerImpl;
import org.exoplatform.services.resources.LocaleConfig;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.rest.http.PATCH;
import org.exoplatform.services.rest.resource.ResourceContainer;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.services.thumbnail.ImageThumbnailService;
import org.exoplatform.services.user.UserStateService;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.model.Profile.UpdateType;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.manager.RelationshipManager;
import org.exoplatform.social.core.model.Attachment;
import org.exoplatform.social.core.model.AvatarAttachment;
import org.exoplatform.social.core.model.BannerAttachment;
import org.exoplatform.social.core.profile.ProfileFilter;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;
import org.exoplatform.social.core.search.Sorting;
import org.exoplatform.social.core.service.LinkProvider;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.core.storage.IdentityStorageException;
import org.exoplatform.social.rest.api.EntityBuilder;
import org.exoplatform.social.rest.api.ErrorResource;
import org.exoplatform.social.rest.api.RestUtils;
import org.exoplatform.social.rest.entity.CollectionEntity;
import org.exoplatform.social.rest.entity.DataEntity;
import org.exoplatform.social.rest.entity.ExperienceEntity;
import org.exoplatform.social.rest.entity.ProfileFormFieldErrorEntity;
import org.exoplatform.social.rest.entity.IMEntity;
import org.exoplatform.social.rest.entity.OnboardingEmailEntity;
import org.exoplatform.social.rest.entity.PhoneEntity;
import org.exoplatform.social.rest.entity.ProfileEntity;
import org.exoplatform.social.rest.entity.ProfilePropertySettingEntity;
import org.exoplatform.social.rest.entity.SpaceEntity;
import org.exoplatform.social.rest.entity.URLEntity;
import org.exoplatform.social.rest.entity.UserEntity;
import org.exoplatform.social.service.rest.api.VersionResources;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;
import org.exoplatform.web.login.recovery.PasswordRecoveryService;
import org.exoplatform.web.security.security.CookieTokenService;
import org.exoplatform.web.security.security.OnboardingTokenService;
import org.exoplatform.web.security.security.RemindPasswordTokenService;

import io.meeds.portal.security.service.SessionRevocationService;
import io.meeds.social.core.identity.model.UserExportFilter;
import io.meeds.social.core.identity.model.UserExportResult;
import io.meeds.social.core.identity.model.UserImportResult;
import io.meeds.social.core.identity.service.AccountKindService;
import io.meeds.social.core.identity.service.UserExportService;
import io.meeds.social.core.identity.service.UserImportService;
import io.meeds.social.core.profileproperty.constant.ProfileFormKind;
import io.meeds.social.core.profileproperty.exception.ProfileFormFieldException;
import io.meeds.social.core.profileproperty.model.ProfilePropertyValue;
import io.meeds.social.core.profileproperty.service.ProfileFormFieldService;
import io.meeds.social.core.profileproperty.util.ProfilePropertyValueUtil;
import io.meeds.social.image.plugin.FileThumbnailPlugin;
import io.meeds.social.security.plugin.EmailChangeOtpPlugin;
import io.meeds.social.space.constant.UserSpacesScope;
import io.meeds.web.security.plugin.OtpPlugin;
import io.meeds.web.security.service.OtpService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.SneakyThrows;

/**
 * Provides REST Services for manipulating jobs related to users.
 */

@Path(VersionResources.VERSION_ONE + "/social/users")
@Tag(name = VersionResources.VERSION_ONE +
    "/social/users", description = "Operations on users with their activities, connections and spaces")
public class UserRest implements ResourceContainer, Startable {

  private static final String BULK_ENABLE                  = "enable";

  private static final String BULK_DISABLE                 = "disable";

  private static final String UPLOAD_ID_PROGRESS_NOT_FOUND = "UPLOAD_ID_PROGRESS:NOT_FOUND";

  private static final String NUL = String.valueOf((char) 0);

  private static final String             EMAIL_MSG_PREFIX            = "EMAIL:";

  /**
   * The OTP method whose code goes to the address of the account: an email
   * change needs it beside the code sent to the new address
   */
  private static final String             CURRENT_EMAIL_OTP_METHOD    = "email";

  private static final String             FIRSTNAME_MSG_PREFIX        = "FIRSTNAME:";

  private static final String             LASTNAME_MSG_PREFIX         = "LASTNAME:";

  private static final String             PASSWORD_MSG_PREFIX         = "PASSWORD:";

  private static final String             USERNAME_MSG_PREFIX         = "USERNAME:";

  private static final String             IMAGE_PNG_MEDIA_TYPE        = "image/png";

  /**
   * Creation source stamped on accounts provisioned through this API, as
   * opposed to the "ui" source stamped by the users management screens
   * (org.exoplatform.portal.rest.UserRestResourcesV1#CREATION_SOURCE_UI). It
   * marks accounts whose lifecycle is driven by the integrating system, which
   * excludes them from the self service account deactivation.
   */
  public static final String              CREATION_SOURCE_API         = "api";

  private static final String             THIRD_USER_FIELD            = "thirdField";

  private static final String             USER_DISPLAYED_PHONE        = "displayedPhone";

  private static final String             USER_DISPLAYED_EMAIL        = "displayedEmail";

  private static final String             SECOND_USER_FIELD           = "secondField";

  private static final String             FIRST_USER_FIELD            = "firstField";

  public static final String              PROFILE_DEFAULT_BANNER_URL  = "/skin/images/banner/DefaultUserBanner.png";

  public static final String              PROFILE_DEFAULT_AVATAR_URL  = "/skin/images/avatar/DefaultUserAvatar.png";

  private static final String             ONLINE                      = "online";

  private static final String             INTERNAL                    = "internal";

  private static final String             CONNECTED                   = "connected";

  public static final String              USER_CARD_SETTINGS          = "UserCardSettings";

  private static final CacheControl       CACHE_CONTROL               = new CacheControl();

  private static final CacheControl       NO_STORE_CACHE_CONTROL      = new CacheControl();

  private static final CacheControl       PRIVATE_CACHE_CONTROL       = new CacheControl();

  private static final Date               DEFAULT_IMAGES_LAST_MODIFED = new Date();

  private static final long               DEFAULT_IMAGES_HASH         = DEFAULT_IMAGES_LAST_MODIFED.getTime();

  // 3 days
  private static final int                CACHE_IN_SECONDS            = 3 * 86400;

  private static final int                CACHE_IN_MILLI_SECONDS      = CACHE_IN_SECONDS * 1000;

  private static final UserFieldValidator USERNAME_VALIDATOR          = new UserFieldValidator("userName", true, false);

  private static final UserFieldValidator EMAIL_VALIDATOR             = new UserFieldValidator("email", false, false);

  private static final UserFieldValidator LASTNAME_VALIDATOR          = new UserFieldValidator("lastName", false, true);

  private static final UserFieldValidator FIRSTNAME_VALIDATOR         = new UserFieldValidator("firstName", false, true);

  private static final UserFieldValidator PASSWORD_VALIDATOR          = new UserFieldValidator("password", false, false, 8, 255);

  /**
   * Code answered as 400 when the onboarding message exceeds its limit
   */
  public static final String              MESSAGE_TOO_LONG            = "MESSAGE:TOO_LONG";

  /**
   * Code answered as 500 when the onboarding email could not be sent
   */
  public static final String              ONBOARDING_SEND_FAILED      = "ONBOARDING:SEND_FAILED";

  private UserACL                         userACL;

  private OrganizationService             organizationService;

  private IdentityManager                 identityManager;

  private RelationshipManager             relationshipManager;

  private UserStateService                userStateService;

  private UserExportService               userExportService;

  private UserImportService               userImportService;

  private SpaceService                    spaceService;

  private ImageThumbnailService           imageThumbnailService;

  private ProfilePropertyService          profilePropertyService;

  private PasswordRecoveryService         passwordRecoveryService;

  private LocaleConfigService             localeConfigService;

  private static final Log                LOG                         = ExoLogger.getLogger(UserRest.class);

  private byte[]                          defaultUserAvatar           = null;

  private byte[]                          defaultUserBanner           = null;

  private UploadService                   uploadService;

  private SettingService                  settingService;

  private OtpService                      otpService;

  private AccountKindService              accountKindService;
  private final ProfileFormFieldService   profileFormFieldService;
  private CookieTokenService              cookieTokenService;

  private RemindPasswordTokenService      remindPasswordTokenService;

  private OnboardingTokenService          onboardingTokenService;

  private ExecutorService                 importExecutorService       = null;

  public UserRest(UserACL userACL, // NOSONAR
                  OrganizationService organizationService,
                  IdentityManager identityManager,
                  RelationshipManager relationshipManager,
                  UserStateService userStateService,
                  SpaceService spaceService,
                  UploadService uploadService,
                  UserExportService userExportService,
                  UserImportService userImportService,
                  ImageThumbnailService imageThumbnailService,
                  ProfilePropertyService profilePropertyService,
                  PasswordRecoveryService passwordRecoveryService,
                  LocaleConfigService localeConfigService,
                  SettingService settingService,
                  OtpService otpService,
                  AccountKindService accountKindService,
                  ProfileFormFieldService profileFormFieldService,
                  CookieTokenService cookieTokenService,
                  RemindPasswordTokenService remindPasswordTokenService,
                  OnboardingTokenService onboardingTokenService) {
    this.userACL = userACL;
    this.organizationService = organizationService;
    this.identityManager = identityManager;
    this.relationshipManager = relationshipManager;
    this.userStateService = userStateService;
    this.spaceService = spaceService;
    this.uploadService = uploadService;
    this.userExportService = userExportService;
    this.userImportService = userImportService;
    this.imageThumbnailService = imageThumbnailService;
    this.profilePropertyService = profilePropertyService;
    this.passwordRecoveryService = passwordRecoveryService;
    this.localeConfigService = localeConfigService;
    this.otpService = otpService;
    this.accountKindService = accountKindService;
    this.profileFormFieldService = profileFormFieldService;
    this.cookieTokenService = cookieTokenService;
    this.remindPasswordTokenService = remindPasswordTokenService;
    this.onboardingTokenService = onboardingTokenService;
    this.importExecutorService = Executors.newSingleThreadExecutor();
    this.settingService = settingService;

    CACHE_CONTROL.setMaxAge(CACHE_IN_SECONDS);
    NO_STORE_CACHE_CONTROL.setNoStore(true);
    NO_STORE_CACHE_CONTROL.setPrivate(true);
    PRIVATE_CACHE_CONTROL.setPrivate(true);
  }

  @Override
  public void stop() {
    this.importExecutorService.shutdownNow();
  }

  @GET
  @RolesAllowed("users")
  @Operation(summary = "Gets all users", method = "GET", description = "Using the query param \"q\" to filter the target users, ex: \"q=jo*\" returns all the users beginning by \"jo\"." +
      "Using the query param \"status\" to filter the target users, ex: \"status=online*\" returns the visible online users." +
      "Using the query params \"status\" and \"spaceId\" together to filter the target users, ex: \"status=online*\" and \"spaceId=1*\" returns the visible online users who are member of space with id=1." +
      "The params \"status\" and \"spaceId\" cannot be used with \"q\" param since it will falsify the \"limit\" param which is 20 by default. If these 3 parameters are used together, the parameter \"q\" will be ignored," +
      "the current user \"excludeCurrentUser\" will be excluded." +
      " The lists of a guest hold only the members of the guest's own spaces.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "404", description = "Resource not found"),
    @ApiResponse(responseCode = "500", description = "Internal server error due to data encoding"),
    @ApiResponse(responseCode = "400", description = "Invalid query input") })
  public Response getUsers( // NOSONAR
                           @Context
                           UriInfo uriInfo,
                           @Context
                           HttpServletRequest request,
                           @Parameter(description = "User name information to filter, ex: user name, last name, first name or full name")
                           @QueryParam("q")
                           String q,
                           @Parameter(description = "Is search with email")
                           @QueryParam("searchEmail")
                           boolean searchEmail,
                           @Parameter(description = "Is search with username")
                           @QueryParam("searchUsername")
                           boolean searchUsername,
                           @Parameter(description = "User status to filter online users, ex: online")
                           @QueryParam("status")
                           String status,
                           @Parameter(description = "User type to filter, ex: internal, external")
                           @DefaultValue("internal")
                           @QueryParam("userType")
                           String userType,
                           @Parameter(description = "Is connected users")
                           @QueryParam("isConnected")
                           String isConnected,
                           @Parameter(description = "Space id to filter only its members, ex: 1")
                           @QueryParam("spaceId")
                           List<Long> spaceIds,
                           @Parameter(description = "Group id to filter only its members, ex: /platform")
                           @QueryParam("groupId")
                           List<String> groupIds,
                           @Parameter(description = "When filtering by groupId, whether to also include members inherited through nested groups")
                           @Schema(defaultValue = "false")
                           @QueryParam("includeInheritedMemberships")
                           boolean includeInheritedMemberships,
                           @Parameter(description = "Is disabled users")
                           @Schema(defaultValue = "false")
                           @QueryParam("isDisabled")
                           boolean isDisabled,
                           @Parameter(description = "Enrollment status, ex: enrolled, not enrolled, no possible enrollment")
                           @QueryParam("enrollmentStatus")
                           String enrollmentStatus,
                           @Parameter(description = "the current user will be excluded in the list")
                           @Schema(defaultValue = "false")
                           @QueryParam("excludeCurrentUser")
                           boolean excludeCurrentUser,
                           @Parameter(description = "List of included users")
                           @Schema(defaultValue = "false")
                           @QueryParam("includeUser")
                           List<String> includeUsers,
                           @Parameter(description = "Returning the progress of a ")
                           @Schema(defaultValue = "false")
                           @QueryParam("exportId")
                           String exportId,
                           @Parameter(description = "Whether to export users or not")
                           @Schema(defaultValue = "false")
                           @QueryParam("export")
                           boolean exportFile,
                           @Parameter(description = "Whether to download exported users")
                           @Schema(defaultValue = "false")
                           @QueryParam("download")
                           boolean download,
                           @Parameter(description = "sort Field", required = false)
                           @QueryParam("sortField")
                           String sortField,
                           @Parameter(description = "sort Direction", required = false)
                           @QueryParam("sortDirection")
                           String sortDirection,
                           @Parameter(description = "Offset")
                           @Schema(defaultValue = "0")
                           @QueryParam("offset")
                           int offset,
                           @Parameter(description = "Limit")
                           @Schema(defaultValue = "20")
                           @QueryParam("limit")
                           int limit,
                           @Parameter(description = "Returning the number of users found or not")
                           @Schema(defaultValue = "false")
                           @QueryParam("returnSize")
                           boolean returnSize,
                           @Parameter(description = "Asking for a full representation of a specific subresource if any")
                           @QueryParam("expand")
                           String expand) throws Exception {

    String username = request.getRemoteUser();
    boolean isAdministrator = userACL.isAdministrator(ConversationState.getCurrent().getIdentity());
    boolean isGroupsManager = CollectionUtils.isNotEmpty(groupIds) && RestUtils.isOrganizationalUnitsManager(groupIds);
    if (!isAdministrator && CollectionUtils.isNotEmpty(groupIds) && !isGroupsManager) {
      throw new WebApplicationException(Response.Status.FORBIDDEN);
    }
    if (!isAdministrator
        && !isGroupsManager
        && userType != null
        && !userType.equals(INTERNAL)) {
      throw new WebApplicationException(Response.Status.FORBIDDEN);
    }

    if (isDisabled && StringUtils.isNotBlank(q)) {
        Map<String, String> error = Map.of("error", "Unsupported operation: Can't search for disabled users!");
        return Response.status(Response.Status.BAD_REQUEST)
                        .entity(error)
                        .type(MediaType.APPLICATION_JSON)
                        .build();
    }

    if (StringUtils.isNotBlank(exportId) && download) {
      try {
        InputStream inputStream = userExportService.downloadUsersExport(exportId, username);
        return Response.ok(AutoCloseInputStream.builder().setInputStream(inputStream).get())
                       .header("Content-Disposition", "attachment; filename=users.csv")
                       .header("Content-Type", "text/csv")
                       .cacheControl(NO_STORE_CACHE_CONTROL)
                       .build();
      } catch (IllegalAccessException | ObjectNotFoundException | IllegalStateException e) {
        return Response.status(Response.Status.NOT_FOUND).entity(UPLOAD_ID_PROGRESS_NOT_FOUND).build();
      }
    } else if (StringUtils.isNotBlank(exportId)) {
      try {
        UserExportResult exportResult = userExportService.getUsersExportResult(exportId, username);
        if (exportResult == null) {
          return Response.status(Response.Status.NOT_FOUND).entity(UPLOAD_ID_PROGRESS_NOT_FOUND).build();
        } else {
          return Response.ok(exportResult)
                         .type(RestUtils.getJsonMediaType())
                         .cacheControl(NO_STORE_CACHE_CONTROL)
                         .build();
        }
      } catch (IllegalAccessException e) {
        return Response.status(Response.Status.NOT_FOUND).entity(UPLOAD_ID_PROGRESS_NOT_FOUND).build();
      }
    } else if (exportFile) {
      List<Long> exportSpaceIds = spaceIds;
      List<String> exportGroupIds = groupIds;
      boolean exportExcludesCurrentUser = excludeCurrentUser;
      List<String> restrictedGroupIds = spaceService.getUsersListGroupIds(username, spaceIds, groupIds);
      if (restrictedGroupIds != null) {
        // The export service refuses a non-administrator's export left with
        // no group. The guest's export does not depend on the export
        // service's handling of the caller: the guest stays in their own
        // export.
        exportExcludesCurrentUser = false;
        exportSpaceIds = getSpacesOfGroups(restrictedGroupIds).stream()
                                                              .map(space -> Long.valueOf(space.getId()))
                                                              .filter(spaceId -> spaceIds != null && spaceIds.contains(spaceId))
                                                              .toList();
        exportGroupIds = restrictedGroupIds.stream()
                                           .filter(groupId -> groupIds != null && groupIds.contains(groupId))
                                           .toList();
      }
      UserExportFilter userExportFilter = new UserExportFilter(q,
                                                               includeUsers,
                                                               searchEmail,
                                                               searchUsername,
                                                               status,
                                                               userType,
                                                               isConnected,
                                                               exportSpaceIds,
                                                               exportGroupIds,
                                                               includeInheritedMemberships,
                                                               isDisabled,
                                                               enrollmentStatus,
                                                               exportExcludesCurrentUser,
                                                               sortField,
                                                               sortDirection);
      try {
        UserExportResult exportResult = userExportService.exportUsers(userExportFilter, username);
        return Response.ok(exportResult)
                       .type(RestUtils.getJsonMediaType())
                       .cacheControl(NO_STORE_CACHE_CONTROL)
                       .build();
      } catch (IllegalAccessException e) {
        throw new WebApplicationException(Response.Status.FORBIDDEN);
      }
    }
    offset = offset > 0 ? offset : RestUtils.getOffset(uriInfo);
    limit = limit > 0 ? limit : RestUtils.getLimit(uriInfo);

    Identity[] identities;
    int totalSize = 0;

    List<String> restrictedGroupIds = spaceService.getUsersListGroupIds(username, spaceIds, groupIds);
    if (restrictedGroupIds != null && StringUtils.isNotBlank(status) && ONLINE.equals(status)) {
      identities = getOnlineIdentitiesOfSpaces(username, getSpacesOfGroups(restrictedGroupIds), limit);
    } else if (StringUtils.isNotBlank(status) && ONLINE.equals(status)) {
      Space space = null;
      if (CollectionUtils.isNotEmpty(spaceIds)) {
        List<Identity> allIdentities = new ArrayList<>();
        for (Long spaceId : spaceIds) {
          space = spaceService.getSpaceById(spaceId);
          if (space != null) {
            Identity[] onlineIdentity = getOnlineIdentitiesOfSpace(userStateService, username, space, limit);
            allIdentities.addAll(Arrays.asList(onlineIdentity));
          } else {
            return EntityBuilder.getResponse(new ErrorResource("space " + spaceId + " does not exist", "space not found"),
                                             uriInfo,
                                             RestUtils.getJsonMediaType(),
                                             Response.Status.NOT_FOUND);
          }
        }
        identities = allIdentities.toArray(new Identity[0]);
      } else {
        identities = getOnlineIdentities(userStateService, username, limit);
      }
    } else if (restrictedGroupIds != null && restrictedGroupIds.isEmpty()) {
      identities = new Identity[0];
    } else {
      Identity target = identityManager.getOrCreateUserIdentity(username);
      ProfileFilter filter = new ProfileFilter();
      filter.setName(q == null || q.isEmpty() ? "" : q);
      filter.setSearchEmail(searchEmail);
      filter.setSearchHiddenEmail(isAdministrator);
      filter.setSearchUserName(searchUsername);
      filter.setEnabled(!isDisabled);
      Set<String> allGroupIds = new LinkedHashSet<>();
      if (restrictedGroupIds != null) {
        allGroupIds.addAll(restrictedGroupIds);
      } else {
        if (CollectionUtils.isNotEmpty(spaceIds)) {
          List<String> spaceIdsString = spaceIds.stream().map(String::valueOf).toList();
          allGroupIds.addAll(SpaceUtils.getSpaceGroupIds(target.getRemoteId(), spaceIdsString));
        }
        if (CollectionUtils.isNotEmpty(groupIds)) {
          allGroupIds.addAll(groupIds);
          filter.setIncludeInheritedMemberships(includeInheritedMemberships);
        }
      }
      if (CollectionUtils.isNotEmpty(allGroupIds)) {
        filter.setGroupIds(new ArrayList<>(allGroupIds));
      }
      if (StringUtils.isNotBlank(sortField)) {
        Sorting.SortBy sortBy = Sorting.SortBy.valueOf(sortField.toUpperCase());
        Sorting.OrderBy orderBy = Sorting.OrderBy.ASC;
        if (StringUtils.isNotBlank(sortDirection)) {
          orderBy = Sorting.OrderBy.valueOf(sortDirection.toUpperCase());
        }
        filter.setSorting(new Sorting(sortBy, orderBy));
      }
      filter.setUserType(userType);
      filter.setConnected(isConnected != null ? isConnected.equals(CONNECTED) : null);
      filter.setEnrollmentStatus(enrollmentStatus);
      boolean leaveOutCaller = target != null
                               && excludeCurrentUser
                               && (CollectionUtils.isNotEmpty(filter.getGroupIds())
                                   || StringUtils.isNotBlank(filter.getUserType()));
      if (leaveOutCaller) {
        // No viewer identity is set: the groups and the user type must apply
        // to the search, and the caller is left out of the page and the size
        // below
        filter.setExcludedIdentityList(Collections.singletonList(target));
      } else if (target != null && excludeCurrentUser) {
        filter.setViewerIdentity(target);
      }
      ListAccess<Identity> list = identityManager.getIdentitiesByProfileFilter(OrganizationIdentityProvider.NAME, filter, true);
      if (leaveOutCaller) {
        identities = loadWithout(list, target, offset, limit);
        if (returnSize) {
          totalSize = getSizeWithout(list, filter, target);
        }
      } else {
        identities = list.load(offset, limit);
        if (returnSize) {
          totalSize = list.getSize();
        }
      }
    }
    List<DataEntity> profileInfos = new ArrayList<>();
    for (Identity identity : identities) {
      ProfileEntity profileInfo = EntityBuilder.buildEntityProfile(identity.getProfile(), uriInfo.getPath(), groupIds, expand);
      //
      profileInfos.add(profileInfo.getDataEntity());
    }
    CollectionEntity collectionUser = new CollectionEntity(profileInfos, EntityBuilder.USERS_TYPE, offset, limit);
    if (returnSize) {
      collectionUser.setSize(totalSize);
    }

    return EntityBuilder.getResponse(collectionUser, uriInfo, RestUtils.getJsonMediaType(), Response.Status.OK);
  }

  @POST
  @Produces(MediaType.APPLICATION_JSON)
  @Path("/advancedfilter")
  @RolesAllowed("users")
  @Operation(summary = "Gets all users or connections by advanced filter", method = "POST", description = "")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "Invalid query input"),
    @ApiResponse(responseCode = "404", description = "Resource not found") })
  public Response getUsersOrConnectionsByAdvancedFilter(// NOSONAR
                                                        @Context
                                                        UriInfo uriInfo,
                                                        @Parameter(description = "User type to filter, ex: internal, external")
                                                        @DefaultValue("internal")
                                                        @QueryParam("userType")
                                                        String userType,
                                                        @Parameter(description = "Filter type to filter , ex all , connection")
                                                        @DefaultValue("all")
                                                        @QueryParam("filterType")
                                                        String filterType,
                                                        @Parameter(description = "Is disabled users")
                                                        @Schema(defaultValue = "false")
                                                        @QueryParam("isDisabled")
                                                        boolean isDisabled,
                                                        @Parameter(description = "Offset")
                                                        @Schema(defaultValue = "0")
                                                        @QueryParam("offset")
                                                        int offset,
                                                        @Parameter(description = "Limit")
                                                        @Schema(defaultValue = "20")
                                                        @QueryParam("limit")
                                                        int limit,
                                                        @Parameter(description = "Returning the number of users found or not")
                                                        @Schema(defaultValue = "false")
                                                        @QueryParam("returnSize")
                                                        boolean returnSize,
                                                        @Parameter(description = "Asking for a full representation of a specific subresource if any")
                                                        @QueryParam("expand")
                                                        String expand,
                                                        @RequestBody(description = "pam user settings profile", required = true)
                                                        Map<String, String> settings,
                                                        @Parameter(description = "User name information to filter, ex: user name, last name, first name or full name")
                                                        @QueryParam("q")
                                                        String q,
                                                        @Parameter(description = "Whether to search for exact word or words containing it")
                                                        @QueryParam("wildCardSearch")
                                                        String wildcardSearch,
                                                        @Parameter(description = "Whether to exclude current user from search result")
                                                        @QueryParam("excludeCurrentUser")
                                                        boolean excludeCurrentUser) throws Exception {

    String userId;
    try {
      userId = ConversationState.getCurrent().getIdentity().getUserId();
    } catch (Exception e) {
      return Response.status(HTTPStatus.UNAUTHORIZED).build();
    }
    if (StringUtils.isBlank(userId)) {
      return Response.status(HTTPStatus.UNAUTHORIZED).build();
    }

    try {
      Identity target = identityManager.getOrCreateUserIdentity(userId);
      if (target == null) {
        throw new WebApplicationException(Response.Status.BAD_REQUEST);
      }

      boolean isAdministrator = userACL.isAdministrator(ConversationState.getCurrent().getIdentity());
      if (!isAdministrator
          && userType != null
          && !userType.equals(INTERNAL)) {
        throw new WebApplicationException(Response.Status.FORBIDDEN);
      }

      offset = offset > 0 ? offset : RestUtils.getOffset(uriInfo);
      limit = limit > 0 ? limit : RestUtils.getLimit(uriInfo);
      Identity[] identities;
      int totalSize = 0;
      ProfileFilter filter = new ProfileFilter();
      filter.setName(q == null || q.isEmpty() ? "" : q);
      filter.setSearchHiddenEmail(isAdministrator);
      if (filterType.equals("all")) {
        filter.setEnabled(!isDisabled);
        if (!isDisabled) {
          filter.setUserType(userType);
        }
      }
      if (excludeCurrentUser) {
        filter.setExcludedIdentityList(Collections.singletonList(target));
      }
      if (settings != null) {
        settings.replaceAll((key, value) -> value.trim());
      }
      filter.setProfileSettings(settings);
      if (StringUtils.isNotBlank(wildcardSearch)) {
        filter.setWildcardSearch(Boolean.parseBoolean(wildcardSearch));
      }
      List<String> restrictedGroupIds = filterType.equals("all") ? spaceService.getUsersListGroupIds(userId, null, null) : null;
      ListAccess<Identity> list;
      if (restrictedGroupIds != null && restrictedGroupIds.isEmpty()) {
        list = new ListAccessImpl<>(Identity.class, Collections.emptyList());
      } else if (filterType.equals("all")) {
        if (restrictedGroupIds != null) {
          filter.setGroupIds(restrictedGroupIds);
        }
        list = identityManager.getIdentitiesByProfileFilter(OrganizationIdentityProvider.NAME, filter, true);
      } else {
        list = relationshipManager.getConnectionsByFilter(target, filter);
      }
      identities = list.load(offset, limit);
      if (returnSize) {
        totalSize = list.getSize();
      }
      List<DataEntity> profileInfos = new ArrayList<>();
      for (Identity identity : identities) {
        if (identity != null) {
          ProfileEntity profileInfo = EntityBuilder.buildEntityProfile(identity.getProfile(), uriInfo.getPath(), expand);
          //
          profileInfos.add(profileInfo.getDataEntity());
        }
      }
      CollectionEntity collectionUser = new CollectionEntity(profileInfos, EntityBuilder.USERS_TYPE, offset, limit);
      if (returnSize) {
        collectionUser.setSize(totalSize);
      }

      return EntityBuilder.getResponse(collectionUser, uriInfo, RestUtils.getJsonMediaType(), Response.Status.OK);
    } catch (Exception e) {
      LOG.error("Unable to get users or connections with advanced filter", e);
      return Response.status(HTTPStatus.INTERNAL_ERROR).entity(e.getMessage()).build();
    }
  }

  @POST
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("administrators")
  @Operation(summary = "Creates a new user", method = "POST", description = "This creates the user if the authenticated user is in the /platform/administrators group.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "Invalid query input") })
  public Response addUser(
                          @Context
                          UriInfo uriInfo,
                          @Context
                          HttpServletRequest request,
                          @Parameter(description = "Asking for a full representation of a specific subresource if any")
                          @QueryParam("expand")
                          String expand,
                          @RequestBody(description = "User object to be created, ex:<br />" +
                              "{<br />\"username\": \"john\"," +
                              "<br />\"password\": \"gtngtn\"," +
                              "<br />\"email\": \"john@exoplatform.com\"," +
                              "<br />\"firstname\": \"John\"," +
                              "<br />\"lastname\": \"Smith\"<br />}", required = true)
                          UserEntity model) throws Exception {
    if (!UserAccountConfirmation.isConfirmed(request)) {
      return UserAccountConfirmation.otpRequired();
    }
    if (model.isNotValid()) {
      throw new WebApplicationException(Response.Status.UNAUTHORIZED);
    }

    // check if the user is already exist
    Identity identity = identityManager.getOrCreateUserIdentity(model.getUsername());
    if (identity != null) {
      throw new WebApplicationException(Response.Status.BAD_REQUEST);
    }
    if (isEmailAlreadyExists(model.getUsername(), model.getEmail())) {
      throw new WebApplicationException(Response.Status.FORBIDDEN);
    }

    Locale locale = request == null ? Locale.ENGLISH : request.getLocale();

    String errorMessage = USERNAME_VALIDATOR.validate(locale, model.getUsername());
    if (StringUtils.isNotBlank(errorMessage)) {
      return Response.status(Response.Status.BAD_REQUEST).entity(USERNAME_MSG_PREFIX + errorMessage).build();
    }

    errorMessage = PASSWORD_VALIDATOR.validate(locale, model.getPassword());
    if (StringUtils.isNotBlank(errorMessage)) {
      return Response.status(Response.Status.BAD_REQUEST).entity(PASSWORD_MSG_PREFIX + errorMessage).build();
    }

    errorMessage = LASTNAME_VALIDATOR.validate(locale, model.getLastname());
    if (StringUtils.isNotBlank(errorMessage)) {
      return Response.status(Response.Status.BAD_REQUEST).entity(LASTNAME_MSG_PREFIX + errorMessage).build();
    }

    errorMessage = FIRSTNAME_VALIDATOR.validate(locale, model.getFirstname());
    if (StringUtils.isNotBlank(errorMessage)) {
      return Response.status(Response.Status.BAD_REQUEST).entity(FIRSTNAME_MSG_PREFIX + errorMessage).build();
    }

    errorMessage = EMAIL_VALIDATOR.validate(locale, model.getEmail());
    if (StringUtils.isNotBlank(errorMessage)) {
      return Response.status(Response.Status.BAD_REQUEST).entity(EMAIL_MSG_PREFIX + errorMessage).build();
    }

    // Create new user
    UserHandler userHandler = organizationService.getUserHandler();
    User user = userHandler.createUserInstance(model.getUsername());
    user.setFirstName(model.getFirstname());
    user.setLastName(model.getLastname());
    user.setEmail(model.getEmail());
    user.setPassword(model.getPassword());
    user.setCreationSource(CREATION_SOURCE_API);
    userHandler.createUser(user, true);
    //
    return EntityBuilder.getResponse(EntityBuilder.buildEntityProfile(model.getUsername(), uriInfo.getPath(), expand),
                                     uriInfo,
                                     RestUtils.getJsonMediaType(),
                                     Response.Status.OK);
  }

  @POST
  @Path("form-fields/validate")
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("administrators")
  @Operation(summary = "Checks the additional fields of an account to create", method = "POST",
             description = "Applies the rules of the attributes listed in the account form to the values sent, and writes nothing")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "The values are accepted"),
      @ApiResponse(responseCode = "400", description = "A value is refused: the body holds the refusal's code and the attribute's name"),
      @ApiResponse(responseCode = "403", description = "The user is no administrator, or has not confirmed the session"), })
  public Response validateFormFields(@Context HttpServletRequest request,
                                     @Parameter(description = "Whether every Required attribute of the account form must be sent")
                                     @QueryParam("complete")
                                     @DefaultValue("true")
                                     boolean complete,
                                     @RequestBody(description = "The values, each as {propertyName, value} or {propertyName, values}", required = true)
                                     List<ProfilePropertyValue> values) {
    if (!UserAccountConfirmation.isConfirmed(request)) {
      return UserAccountConfirmation.otpRequired();
    }
    try {
      profileFormFieldService.validate(values, ProfileFormKind.ACCOUNT, complete, null);
      return Response.ok().build();
    } catch (ProfileFormFieldException e) {
      return getFormFieldRefusal(e);
    }
  }

  @POST
  @Path("{id}/form-fields/validate")
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("administrators")
  @Operation(summary = "Checks the additional fields of an account to edit", method = "POST",
             description = "Applies the rules of the attributes listed in the account form to the values sent, against the values the user's profile holds, and writes nothing")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "The values are accepted"),
      @ApiResponse(responseCode = "400", description = "A value is refused: the body holds the refusal's code and the attribute's name"),
      @ApiResponse(responseCode = "403", description = "The user is no administrator, or has not confirmed the session"),
      @ApiResponse(responseCode = "404", description = "The user does not exist or is deleted"), })
  public Response validateUserFormFields(@Context HttpServletRequest request,
                                         @Parameter(description = "User name", required = true)
                                         @PathParam("id")
                                         String username,
                                         @RequestBody(description = "The values changed, each as {propertyName, value} or {propertyName, values}; an attribute sent empty is checked as a clear of its value", required = true)
                                         List<ProfilePropertyValue> values) {
    if (!UserAccountConfirmation.isConfirmed(request)) {
      return UserAccountConfirmation.otpRequired();
    }
    try {
      Profile stored = profileFormFieldService.getProfile(username);
      profileFormFieldService.validate(values, ProfileFormKind.ACCOUNT, false, stored);
      return Response.ok().build();
    } catch (ObjectNotFoundException _) {
      return Response.status(Status.NOT_FOUND).build();
    } catch (ProfileFormFieldException e) {
      return getFormFieldRefusal(e);
    }
  }

  @PUT
  @Path("{id}/form-fields")
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("administrators")
  @Operation(summary = "Saves the additional fields of an account", method = "PUT",
             description = "Applies the rules of the attributes listed in the account form to the values sent, then writes them in the user's profile")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "204", description = "The values are saved"),
      @ApiResponse(responseCode = "400", description = "A value is refused: the body holds the refusal's code and the attribute's name"),
      @ApiResponse(responseCode = "403", description = "The user is no administrator, or has not confirmed the session"),
      @ApiResponse(responseCode = "404", description = "The user does not exist or is deleted"), })
  public Response saveFormFields(@Context HttpServletRequest request,
                                 @Parameter(description = "User name", required = true)
                                 @PathParam("id")
                                 String username,
                                 @Parameter(description = "true for an account just created: every Required attribute must be sent and an attribute sent empty is ignored; false on edition, where an attribute sent empty clears its value")
                                 @QueryParam("complete")
                                 @DefaultValue("true")
                                 boolean complete,
                                 @RequestBody(description = "The values, each as {propertyName, value} or {propertyName, values}", required = true)
                                 List<ProfilePropertyValue> values) {
    if (!UserAccountConfirmation.isConfirmed(request)) {
      return UserAccountConfirmation.otpRequired();
    }
    try {
      Profile stored = profileFormFieldService.getProfile(username);
      Map<String, Object> profileValues = profileFormFieldService.validate(values,
                                                                           ProfileFormKind.ACCOUNT,
                                                                           complete,
                                                                           complete ? null : stored);
      profileFormFieldService.save(username, profileValues, getCurrentUser());
      return Response.noContent().build();
    } catch (ObjectNotFoundException _) {
      return Response.status(Status.NOT_FOUND).build();
    } catch (ProfileFormFieldException e) {
      return getFormFieldRefusal(e);
    }
  }

  @GET
  @Path("{id}")
  @RolesAllowed("users")
  @Produces(MediaType.APPLICATION_JSON)
  @Operation(summary = "Gets a specific user by user name", method = "GET", description = "This can only be done by the logged in user.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "404", description = "Resource not found"),
    @ApiResponse(responseCode = "500", description = "Internal server error due to data encoding"),
    @ApiResponse(responseCode = "400", description = "Invalid query input") })
  public Response getUserById(
                              @Context
                              UriInfo uriInfo,
                              @Context
                              Request request,
                              @Parameter(description = "User name", required = true)
                              @PathParam("id")
                              String id,
                              @Parameter(description = "Asking for a full representation of a specific subresource if any")
                              @QueryParam("expand")
                              String expand) {
    Identity identity = identityManager.getOrCreateUserIdentity(id);
    //
    if (identity == null) {
      throw new WebApplicationException(Response.Status.UNAUTHORIZED);
    }

    org.exoplatform.services.security.Identity authenticatedUserIdentity = ConversationState.getCurrent().getIdentity();
    String authenticatedUser = authenticatedUserIdentity.getUserId();

    String expandedSettings = expand;
    if (expand != null && expand.contains("settings")) {
      expandedSettings =
                       String.valueOf(Objects.hash(EntityBuilder.buildEntityProfilePropertySettingList(profilePropertyService.getPropertySettings()
                                                                                                                             .stream()
                                                                                                                             .filter(prop -> prop.isVisible()
                                                                                                                                             || prop.isEditable())
                                                                                                                             .toList(),
                                                                                                       profilePropertyService,
                                                                                                       ProfilePropertyService.LABELS_OBJECT_TYPE,
                                                                                                       Long.parseLong(identity.getId()))));
    }

    // Get configured properties for cache
    // Get values of properties configured for the user card
    List<String> configuredCardProperties = new ArrayList<>();
    SettingValue<?> userCardFirstFieldSetting =
                                              settingService.get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                                 new org.exoplatform.commons.api.settings.data.Scope(org.exoplatform.commons.api.settings.data.Scope.GLOBAL.getName(),
                                                                                                                     USER_CARD_SETTINGS),
                                                                 "UserCardFirstFieldSetting");
    SettingValue<?> userCardSecondFieldSetting =
                                               settingService.get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                                  new org.exoplatform.commons.api.settings.data.Scope(org.exoplatform.commons.api.settings.data.Scope.GLOBAL.getName(),
                                                                                                                      USER_CARD_SETTINGS),
                                                                  "UserCardSecondFieldSetting");
    SettingValue<?> userCardThirdFieldSetting =
                                              settingService.get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                                 new org.exoplatform.commons.api.settings.data.Scope(org.exoplatform.commons.api.settings.data.Scope.GLOBAL.getName(),
                                                                                                                     USER_CARD_SETTINGS),
                                                                 "UserCardThirdFieldSetting");
    if (userCardFirstFieldSetting != null) {
      configuredCardProperties.add((String) userCardFirstFieldSetting.getValue());
    } else {
      configuredCardProperties.add("position");
    }
    if (userCardSecondFieldSetting != null) {
      configuredCardProperties.add((String) userCardSecondFieldSetting.getValue());
    } else {
      configuredCardProperties.add("team");
    }
    if (userCardThirdFieldSetting != null) {
      configuredCardProperties.add((String) userCardThirdFieldSetting.getValue());
    } else {
      configuredCardProperties.add("city");
    }

    long cacheTime = identity.getCacheTime();
    String eTagValue = String.valueOf(Objects.hash(cacheTime,
                                                   authenticatedUser,
                                                   expandedSettings,
                                                   configuredCardProperties,
                                                   LocalizationFilter.getCurrentLocale(),
                                                   EntityBuilder.getProfileSettingsEtagValue(),
                                                   EntityBuilder.getAnonymizationEtagValue(),
                                                   EntityBuilder.getEmbeddedManagersCacheTimes(identity,
                                                                                               expand,
                                                                                               identityManager)));

    EntityTag eTag = new EntityTag(eTagValue, true);
    Response.ResponseBuilder builder = request.evaluatePreconditions(eTag);
    if (builder == null) {
      ProfileEntity profileInfo = EntityBuilder.buildEntityProfile(identity.getProfile(), uriInfo.getPath(), expand);
      builder = Response.ok(profileInfo.getDataEntity(), MediaType.APPLICATION_JSON);
      builder.tag(eTag);
      builder.lastModified(new Date(cacheTime));
      builder.expires(new Date(cacheTime));
    }
    builder.cacheControl(PRIVATE_CACHE_CONTROL);
    return builder.build();
  }

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  @Path("email/{email}")
  @RolesAllowed("users")
  @Operation(summary = "Gets a specific user by user email", method = "GET", description = "This can only be done by the logged in user.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "404", description = "Resource not found"),
    @ApiResponse(responseCode = "500", description = "Internal server error due to data encoding"),
    @ApiResponse(responseCode = "400", description = "Invalid query input") })
  public Response getUserByEmail(
                                 @Context
                                 UriInfo uriInfo,
                                 @Parameter(description = "User email", required = true)
                                 @PathParam("email")
                                 String email) throws JSONException {
    User user = getUserByEmail(email);
    Identity identity = user == null ? null : identityManager.getOrCreateUserIdentity(user.getUserName());
    boolean isAdministrator = userACL.isAdministrator(ConversationState.getCurrent().getIdentity());
    if (identity == null || (!isAdministrator && !EntityBuilder.isEmailShown(Long.parseLong(identity.getId())))) {
      return Response.ok().entity("{\"id\":\"" + null + "\"}").cacheControl(NO_STORE_CACHE_CONTROL).build();
    }

    JSONObject jsonProfile = new JSONObject();
    jsonProfile.put("avatarUrl", identity.getProfile().getAvatarUrl());
    jsonProfile.put("fullName", identity.getProfile().getFullName());

    JSONObject jsonObject = new JSONObject();
    jsonObject.put("id", identity.toString());
    jsonObject.put("profile", jsonProfile);
    jsonObject.put("providerId", identity.getProviderId());
    jsonObject.put("remoteId", identity.getRemoteId());

    return Response.ok(jsonObject.toString()).cacheControl(NO_STORE_CACHE_CONTROL).build();

  }

  @GET
  @Path("{id}/avatar")
  @Operation(summary = "Gets a specific user avatar by username", method = "GET", description = "The user avatar will be returned only if there is a currently authenticated user or an anonymous user that has a valid token generated by a Server encryption key.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "404", description = "Resource not found"),
    @ApiResponse(responseCode = "500", description = "Internal server error due to data encoding"),
    @ApiResponse(responseCode = "400", description = "Invalid query input") })
  public Response getUserAvatarById( // NOSONAR
                                    @Context
                                    UriInfo uriInfo,
                                    @Context
                                    Request request,
                                    @Parameter(description = "User name", required = true)
                                    @PathParam("id")
                                    String id,
                                    @Parameter(description = "Whether to retrieve avatar by identity id or username", required = true)
                                    @DefaultValue("false")
                                    @QueryParam("byId")
                                    boolean byId,
                                    @Parameter(description = "The value of lastModified parameter will determine whether the query should be cached by browser or not. If not set, no 'expires HTTP Header will be sent'")
                                    @QueryParam("lastModified")
                                    String lastModified,
                                    @Parameter(description = "Resized avatar size, as <width>x<height>. The original is answered when a side is 0. Each side is rounded up to 50, 100, 192, 250, 400, 600, 800, 1200 or 1600, 1600 at most. A smaller image is answered as it is.")
                                    @DefaultValue("100x100")
                                    @QueryParam("size")
                                    String size,
                                    @Parameter(description = "A mandatory valid token that is used to authorize anonymous request")
                                    @QueryParam("r")
                                    String token) throws IOException {

    boolean isDefault = StringUtils.equals(LinkProvider.DEFAULT_IMAGE_REMOTE_ID, id);
    Identity identity = null;
    Long lastUpdated = null;

    Response.ResponseBuilder builder = null;
    if (isDefault) {
      lastUpdated = DEFAULT_IMAGES_LAST_MODIFED.getTime();
    } else {
      identity = byId ? identityManager.getIdentity(Long.parseLong(id)) : identityManager.getOrCreateUserIdentity(id);
      if (identity == null || !identity.isUser()) {
        LOG.debug("Identity of user {} is not found, thus no avatar will be returned", id);
        return Response.status(Status.NOT_FOUND).build();
      } else {
        Profile profile = identity.getProfile();
        if (profile != null) {
          lastUpdated = profile.getAvatarLastUpdated();
        }
      }
    }

    EntityTag eTag = null;
    if (isDefault) {
      eTag = new EntityTag(String.valueOf(DEFAULT_IMAGES_HASH));
    } else if (lastUpdated != null) {
      eTag = new EntityTag(lastUpdated + "-" + size);
    }

    builder = eTag == null ? null : request.evaluatePreconditions(eTag);
    if (builder == null) {
      // a disabled or deleted user always renders with the neutral default
      // avatar: the stored file (or the generated one carrying the user
      // initials) must not leak anymore
      if (isDefault || lastUpdated == null || !identity.isEnable() || identity.isDeleted()) {
        builder = getDefaultAvatarBuilder();
      } else {
        if (RestUtils.isAnonymous() && !LinkProvider.isAttachmentTokenValid(token,
                                                                            OrganizationIdentityProvider.NAME,
                                                                            id,
                                                                            AvatarAttachment.TYPE,
                                                                            lastModified)) {
          LOG.warn("An anonymous user attempts to access avatar of user {} without a valid access token", id);
          return Response.status(Status.NOT_FOUND).build();
        }

        int[] dimension = RestUtils.parseImageSize(size);
        if (dimension == null) {
          return Response.status(Status.BAD_REQUEST).entity(RestUtils.SIZE_INVALID).build();
        }
        byte[] avatarContent = null;
        try {
          // the description only: the original is read when its content is sent
          FileInfo fileInfo = identityManager.getAvatarFileInfo(identity);
          if (fileInfo != null) {
            FileItem file = null;
            if (dimension[0] != 0 && dimension[1] != 0) {
              file = imageThumbnailService.getOrCreateThumbnail(FileThumbnailPlugin.FILE_TYPE,
                                                                Long.toString(fileInfo.getId()),
                                                                fileInfo.getUpdater(),
                                                                dimension[0],
                                                                dimension[1]);
            }
            if (file == null) {
              // the original size is asked, or there is no small picture
              file = identityManager.getAvatarFile(identity);
            }
            avatarContent = file == null ? null : file.getAsByte();
          }
        } catch (Exception e) {
          LOG.error("Error while resizing avatar of user identity with Id {}, original Image will be returned",
                    identity.getId(),
                    e);
        }
        if (avatarContent != null) {
          builder = Response.ok(avatarContent, IMAGE_PNG_MEDIA_TYPE);
        }
      }
    }

    if (builder == null) {
      InputStream stream = null;
      try {
        stream = identityManager.getAvatarInputStream(identity);
      } catch (Exception e) {
        LOG.warn("Error while reading avatar of user identity with Id {}, default avatar will be returned",
                 identity.getId(),
                 e);
      }
      if (stream == null) {
        // in place of a picture that can't be read: not stored, so that the
        // picture is sent as soon as it can be read
        return getDefaultAvatarBuilder().cacheControl(NO_STORE_CACHE_CONTROL).build();
      }
      builder = Response.ok(stream, IMAGE_PNG_MEDIA_TYPE);
    }
    builder.lastModified(lastUpdated == null ? DEFAULT_IMAGES_LAST_MODIFED : new Date(lastUpdated));
    if (eTag != null) {
      builder.tag(eTag);
    }
    builder.cacheControl(CACHE_CONTROL);
    // If the query has a lastModified parameter, it means that the client
    // will change the lastModified entry when it really changes
    // Which means that we can cache the image in browser side
    // for a long time
    if (StringUtils.isNotBlank(lastModified)) {
      builder.expires(new Date(System.currentTimeMillis() + CACHE_IN_MILLI_SECONDS));
    }
    return builder.build();
  }

  @GET
  @Path("{id}/banner")
  @Operation(summary = "Gets a specific user banner by username", method = "GET", description = "The user avatar will be returned only if there is a currently authenticated user or an anonymous user that has a valid token generated by a Server encryption key.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "404", description = "Resource not found"),
    @ApiResponse(responseCode = "500", description = "Internal server error due to data encoding"),
    @ApiResponse(responseCode = "400", description = "Invalid query input") })
  public Response getUserBannerById( // NOSONAR
                                    @Context
                                    UriInfo uriInfo,
                                    @Context
                                    Request request,
                                    @Parameter(description = "User name", required = true)
                                    @PathParam("id")
                                    String id,
                                    @Parameter(description = "Whether to retrieve banner by identity id or username", required = true)
                                    @DefaultValue("false")
                                    @QueryParam("byId")
                                    boolean byId,
                                    @Parameter(description = "The value of lastModified parameter will determine whether the query should be cached by browser or not. If not set, no 'expires HTTP Header will be sent'")
                                    @QueryParam("lastModified")
                                    String lastModified,
                                    @Parameter(description = "A mandatory valid token that is used to authorize anonymous request")
                                    @QueryParam("r")
                                    String token) throws IOException {

    boolean isDefault = StringUtils.equals(LinkProvider.DEFAULT_IMAGE_REMOTE_ID, id);
    Identity identity = null;
    Long lastUpdated = null;

    Response.ResponseBuilder builder = null;
    if (isDefault) {
      lastUpdated = DEFAULT_IMAGES_LAST_MODIFED.getTime();
    } else {
      identity = byId ? identityManager.getIdentity(Long.parseLong(id)) : identityManager.getOrCreateUserIdentity(id);
      if (identity == null || !identity.isUser()) {
        LOG.debug("Identity of user {} is not found, thus no banner will be returned", id);
        return Response.status(Status.NOT_FOUND).build();
      } else {
        Profile profile = identity.getProfile();
        if (profile != null) {
          lastUpdated = profile.getBannerLastUpdated();
        }
      }
    }

    EntityTag eTag = null;
    if (isDefault) {
      eTag = new EntityTag(String.valueOf(DEFAULT_IMAGES_HASH));
    } else if (lastUpdated != null) {
      eTag = new EntityTag(String.valueOf(lastUpdated));
    }

    builder = eTag == null ? null : request.evaluatePreconditions(eTag);
    if (builder == null) {
      if (isDefault) {
        builder = getDefaultBannerBuilder();
      } else {
        if (RestUtils.isAnonymous() && !LinkProvider.isAttachmentTokenValid(token,
                                                                            OrganizationIdentityProvider.NAME,
                                                                            id,
                                                                            BannerAttachment.TYPE,
                                                                            lastModified)) {
          LOG.warn("An anonymous user attempts to access banner of user {} without a valid access token", id);
          return Response.status(Status.NOT_FOUND).build();
        }

        if (identity.isEnable() && !identity.isDeleted()) {
          InputStream stream = identityManager.getBannerInputStream(identity);
          if (stream != null) {
            /*
             * As recommended in the the RFC1341
             * (https://www.w3.org/Protocols/rfc1341/4_Content-Type.html), we
             * set the banner content-type to "image/png". So, its data would be
             * recognized as "image" by the user-agent
             */
            builder = Response.ok(stream, IMAGE_PNG_MEDIA_TYPE);
            builder.lastModified(lastUpdated == null ? DEFAULT_IMAGES_LAST_MODIFED : new Date(lastUpdated));

            if (eTag != null) {
              builder.tag(eTag);
            }
          } else {
            builder = getDefaultBannerBuilder();
          }
        } else {
          builder = getDefaultBannerBuilder();
        }
      }
    }

    builder.cacheControl(CACHE_CONTROL);
    // If the query has a lastModified parameter, it means that the client
    // will change the lastModified entry when it really changes
    // Which means that we can cache the image in browser side
    // for a long time
    if (StringUtils.isNotBlank(lastModified)) {
      builder.expires(new Date(System.currentTimeMillis() + CACHE_IN_MILLI_SECONDS));
    }
    return builder.build();
  }

  @PATCH
  @Path("{id}")
  @Operation(summary = "Update user property", method = "PATCH", description = "This can only be done by the logged in user.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "204", description = "Request fulfilled but not content returned"),
    @ApiResponse(responseCode = "500", description = "Internal server error due to data encoding"),
    @ApiResponse(responseCode = "403", description = "Unothorized to modify user profile"),
    @ApiResponse(responseCode = "400", description = "Invalid query input") })
  public Response updateUserProfileAttribute(@Context
  HttpServletRequest request,
                                             @Parameter(description = "User name", required = true)
                                             @PathParam("id")
                                             String username,
                                             @Parameter(description = "User profile attribute name", required = true)
                                             @FormParam("name")
                                             String name,
                                             @Parameter(description = "User profile attribute value", required = true)
                                             @FormParam("value")
                                             String value,
                                             @Parameter(description = "OTP Method", required = false)
                                             @FormParam("otpMethod")
                                             String otpMethod,
                                             @Parameter(description = "OTP Code", required = false)
                                             @FormParam("otpCode")
                                             String otpCode,
                                             @Parameter(description = "Code sent to the current email address, for an email change", required = false)
                                             @FormParam("currentOtpCode")
                                             String currentOtpCode) {
    if (StringUtils.isBlank(name)) {
      return Response.status(Status.BAD_REQUEST).entity("'name' parameter is mandatory").build();
    }
    if (value == null) {
      return Response.status(Status.BAD_REQUEST).entity("'value' parameter is mandatory").build();
    }
    String currentUser = getCurrentUser();
    if (!StringUtils.equals(currentUser, username) && !RestUtils.isMemberOfAdminGroup()) {
      return Response.status(Status.UNAUTHORIZED).build();
    }
    if (!StringUtils.equals(currentUser, username) && !UserAccountConfirmation.isConfirmed(request)) {
      return UserAccountConfirmation.otpRequired();
    }

    Locale locale = request == null ? Locale.ENGLISH : request.getLocale();

    Identity userIdentity = getUserIdentity(username);
    Profile profile = userIdentity.getProfile();
    try {
      String fieldName = ProfileEntity.getFieldName(name);
      if (Profile.FIRST_NAME.equals(fieldName)) {
        String errorMessage = FIRSTNAME_VALIDATOR.validate(locale, value);
        if (StringUtils.isNotBlank(errorMessage)) {
          return Response.status(Response.Status.BAD_REQUEST).entity(FIRSTNAME_MSG_PREFIX + errorMessage).build();
        }
      }
      if (Profile.LAST_NAME.equals(fieldName)) {
        String errorMessage = LASTNAME_VALIDATOR.validate(locale, value);
        if (StringUtils.isNotBlank(errorMessage)) {
          return Response.status(Response.Status.BAD_REQUEST).entity(LASTNAME_MSG_PREFIX + errorMessage).build();
        }
      }
      String formerEmail = profile.getEmail();
      if (Profile.EMAIL.equals(fieldName)) {
        if (isExternalStoreUser(username)) {
          return Response.status(Status.FORBIDDEN).build();
        }
        Response response = checkEmail(username, value, otpCode, currentOtpCode, locale);
        if (response != null) {
          return response;
        }
      }
      if (Profile.BANNER.equals(fieldName) && value.equals("DEFAULT_BANNER")) {
        if (!canEdit(getPropertySetting(Profile.BANNER), currentUser)) {
          throw new IllegalAccessException("Not allowed to update non modifiable field 'banner'");
        }
        profile.setListUpdateTypes(Arrays.asList(UpdateType.BANNER));
        profile.setBannerUrl("DEFAULT_BANNER");
        profile.removeProperty(Profile.BANNER);
        identityManager.updateProfile(profile, getCurrentUser(), true);
      } else {
        updateProfileField(profile, fieldName, value, true,currentUser);
        if (Profile.EMAIL.equals(fieldName)) {
          completeEmailChange(request, username, formerEmail, value, otpCode, currentOtpCode);
        }
      }
    } catch (IllegalAccessException e) {
      LOG.error("User {} is not allowed to update attribute {}", currentUser, name);
      return Response.status(Status.UNAUTHORIZED).build();
    } catch (IdentityStorageException e) {
      return Response.serverError().entity(e.getMessageKey()).build();
    } catch (Exception e) {
      return Response.serverError().entity("Can't update Banner, error = " + e.getMessage()).build();
    }
    return Response.noContent().build();
  }

  @PATCH
  @Path("{id}/profile")
  @Operation(summary = "Update set of properties in user profile", method = "PATCH", description = "This can only be done by the logged in user.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "204", description = "Request fulfilled but not content returned"),
    @ApiResponse(responseCode = "500", description = "Internal server error due to data encoding"),
    @ApiResponse(responseCode = "403", description = "Unothorized to modify user profile"),
    @ApiResponse(responseCode = "400", description = "Invalid query input") })
  public Response updateUserProfileAttributes(
                                              @Context
                                              HttpServletRequest request,
                                              @Parameter(description = "User name", required = true)
                                              @PathParam("id")
                                              String username,
                                              @Parameter(description = "OTP Method", required = false)
                                              @QueryParam("otpMethod")
                                              String otpMethod,
                                              @Parameter(description = "OTP Code", required = false)
                                              @QueryParam("otpCode")
                                              String otpCode,
                                              @Parameter(description = "Code sent to the current email address, for an email change", required = false)
                                              @QueryParam("currentOtpCode")
                                              String currentOtpCode,
                                              @RequestBody(description = "User profile attributes map", required = true)
                                              ProfileEntity profileEntity) throws Exception {
    if (StringUtils.isBlank(username)) {
      return Response.status(Status.BAD_REQUEST).entity("'username' path parameter is empty").build();
    }
    if (profileEntity == null) {
      return Response.status(Status.BAD_REQUEST).entity("Use profile entity is mandatory").build();
    }

    String currentUser = getCurrentUser();
    if (!StringUtils.equals(currentUser, username) && !RestUtils.isMemberOfAdminGroup()) {
      return Response.status(Status.UNAUTHORIZED).build();
    }
    if (!StringUtils.equals(currentUser, username) && !UserAccountConfirmation.isConfirmed(request)) {
      return UserAccountConfirmation.otpRequired();
    }

    Locale locale = request == null ? Locale.ENGLISH : request.getLocale();

    String firstName = profileEntity.getFirstname();
    String lastName = profileEntity.getLastname();
    String email = profileEntity.getEmail();

    if (firstName != null) {
      String errorMessage = FIRSTNAME_VALIDATOR.validate(locale, firstName);
      if (StringUtils.isNotBlank(errorMessage)) {
        return Response.status(Response.Status.BAD_REQUEST).entity(FIRSTNAME_MSG_PREFIX + errorMessage).build();
      }
    }
    if (lastName != null) {
      String errorMessage = LASTNAME_VALIDATOR.validate(locale, lastName);
      if (StringUtils.isNotBlank(errorMessage)) {
        return Response.status(Response.Status.BAD_REQUEST).entity(LASTNAME_MSG_PREFIX + errorMessage).build();
      }
    }
    Identity identity = identityManager.getOrCreateUserIdentity(username);
    String formerEmail = identity.getProfile().getEmail();
    boolean emailChange = email != null && !StringUtils.equals(email, formerEmail);
    if (emailChange) {
      if (isExternalStoreUser(username)) {
        return Response.status(Status.FORBIDDEN).build();
      }
      Response response = checkEmail(username, email, otpCode, currentOtpCode, locale);
      if (response != null) {
        return response;
      }
    }

    try {
      Map<String, Object> userProfileProperties = extractPropertiesFromEntities(profileEntity);
      saveProfile(username, userProfileProperties, currentUser);
      if (emailChange) {
        completeEmailChange(request, username, formerEmail, email, otpCode, currentOtpCode);
      }
    } catch (IllegalAccessException e) {
      LOG.error("User {} is not allowed to update attributes", currentUser);
      return Response.status(Status.UNAUTHORIZED).build();
    } catch (Exception e) {
      LOG.error("Error updating user {} attributes", currentUser, e);
      return Response.serverError().build();
    }
    return Response.noContent().build();
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> extractPropertiesFromEntities(ProfileEntity profileEntity) { // NOSONAR
    Map<String, Object> userProfileProperties = new HashMap<>();
    for (String key : profileEntity.getDataEntity().keySet()) {
      if (profileEntity.getDataEntity().get(key) instanceof List<?>) {
        List<Map<String, String>> properties = new ArrayList<>();
        if (key.equalsIgnoreCase(Profile.CONTACT_URLS)) {
          List<URLEntity> urlEntities = (List<URLEntity>) profileEntity.getDataEntity().get(key);
          for (URLEntity url : urlEntities) {
            Map<String, String> urlMap = new HashMap<>();
            urlMap.put(url.getUrl(), url.getUrl());
            properties.add(urlMap);
          }
        } else if (key.equalsIgnoreCase(Profile.EXPERIENCES)) {
          List<ExperienceEntity> experienceEntities = (List<ExperienceEntity>) profileEntity.getDataEntity().get(key);
          for (ExperienceEntity experienceEntity : experienceEntities) {
            Map<String, String> experienceMap = new HashMap<>();
            if (StringUtils.isNotBlank(experienceEntity.getId())) {
              experienceMap.put(Profile.EXPERIENCES_ID, experienceEntity.getId());
            }
            experienceMap.put(Profile.EXPERIENCES_COMPANY, experienceEntity.getCompany());
            experienceMap.put(Profile.EXPERIENCES_DESCRIPTION, experienceEntity.getDescription());
            experienceMap.put(Profile.EXPERIENCES_SKILLS, experienceEntity.getSkills());
            experienceMap.put(Profile.EXPERIENCES_START_DATE, experienceEntity.getStartDate());
            experienceMap.put(Profile.EXPERIENCES_END_DATE, experienceEntity.getEndDate());
            experienceMap.put(Profile.EXPERIENCES_POSITION, experienceEntity.getPosition());
            experienceMap.put(Profile.EXPERIENCES_IS_CURRENT, String.valueOf(experienceEntity.getIsCurrent()));
            properties.add(experienceMap);
          }
        }
        userProfileProperties.put(key, properties);
      } else {
        userProfileProperties.put(key, profileEntity.getDataEntity().get(key));
      }
    }
    return userProfileProperties;
  }

  @PATCH
  @Path("{id}/profile/properties")
  @Operation(summary = "Update set of properties in user profile", method = "PATCH", description = "This can only be done by the logged in user.")
  @ApiResponses(value = { @ApiResponse(responseCode = "204", description = "Request fulfilled but not content returned"),
    @ApiResponse(responseCode = "500", description = "Internal server error due to data encoding"),
    @ApiResponse(responseCode = "403", description = "Unothorized to modify user profile"),
    @ApiResponse(responseCode = "400", description = "Invalid query input") })
  public Response updateUserProfileAttributes(@Context // NOSONAR
  HttpServletRequest request,
                                              @Parameter(description = "User name", required = true)
                                              @PathParam("id")
                                              String username,
                                              @RequestBody(description = "User profile attributes map", required = true)
                                              List<ProfilePropertySettingEntity> profilePropertySettingEntities) {
    if (StringUtils.isBlank(username)) {
      return Response.status(Status.BAD_REQUEST).entity("'username' path parameter is empty").build();
    }
    if (profilePropertySettingEntities == null || profilePropertySettingEntities.isEmpty()) {
      return Response.status(Status.BAD_REQUEST).entity("Use profile properties are mandatory").build();
    }

    String currentUser = getCurrentUser();
    if (!StringUtils.equals(currentUser, username) && !RestUtils.isMemberOfAdminGroup()) {
      return Response.status(Status.UNAUTHORIZED).build();
    }
    if (!StringUtils.equals(currentUser, username) && !UserAccountConfirmation.isConfirmed(request)) {
      return UserAccountConfirmation.otpRequired();
    }
    Locale locale = request == null ? Locale.ENGLISH : request.getLocale();
    Identity userIdentity = getUserIdentity(username);
    Profile profile = userIdentity.getProfile();

    for (ProfilePropertySettingEntity profileProperty : profilePropertySettingEntities) {
      String refusal = checkStorableValue(profileProperty.getPropertyName(), getProfilePropertyValue(profileProperty));
      if (refusal != null) {
        return Response.status(Response.Status.BAD_REQUEST).entity(refusal).build();
      }
    }

    for (ProfilePropertySettingEntity profileProperty : profilePropertySettingEntities) {

      if (profileProperty.getPropertyName().equals(Profile.FIRST_NAME)) {
        String errorMessage = FIRSTNAME_VALIDATOR.validate(locale, profileProperty.getValue());
        if (StringUtils.isNotBlank(errorMessage)) {
          return Response.status(Response.Status.BAD_REQUEST).entity(FIRSTNAME_MSG_PREFIX + errorMessage).build();
        }
      }
      if (profileProperty.getPropertyName().equals(Profile.LAST_NAME)) {
        String errorMessage = LASTNAME_VALIDATOR.validate(locale, profileProperty.getValue());
        if (StringUtils.isNotBlank(errorMessage)) {
          return Response.status(Response.Status.BAD_REQUEST).entity(LASTNAME_MSG_PREFIX + errorMessage).build();
        }
      }
      if (profileProperty.getPropertyName().equals(Profile.EMAIL)
          && !StringUtils.equals(profile.getEmail(), profileProperty.getValue())) {
        return Response.status(Response.Status.BAD_REQUEST).entity("EMAIL:OTP_CODE_MANDATORY").build();
      }
      try {
        updateProfileField(profile, profileProperty.getPropertyName(), getProfilePropertyValue(profileProperty), false, currentUser);
        updateProfilePropertyVisibility(userIdentity, profileProperty);
      } catch (IllegalAccessException e) {
        LOG.error("User {} is not allowed to update attributes", currentUser);
        return Response.status(Status.UNAUTHORIZED).build();
      } catch (Exception e) {
        LOG.error("Error updating user {} attributes", currentUser, e);
        return Response.serverError().build();
      }
    }
    identityManager.updateProfile(profile, getCurrentUser(), true);
    return Response.ok().build();
  }

  /**
   * @param  profileProperty a property sent to the profile properties update
   * @return                 the value the property is written with: its text,
   *                         or, for a multi-valued property or one with
   *                         children, the list of the non blank entries
   *                         ({@code key} and {@code value}) the storage
   *                         serialises
   */
  private Object getProfilePropertyValue(ProfilePropertySettingEntity profileProperty) {
    if (!(profileProperty.isMultiValued() || !profileProperty.getChildren().isEmpty())) {
      return profileProperty.getValue();
    }
    List<Map<String, String>> maps = new ArrayList<>();
    profileProperty.getChildren().forEach(profilePropertySettingEntity -> {
      if (profilePropertySettingEntity.getValue() != null && !profilePropertySettingEntity.getValue().isBlank()
          && (profilePropertySettingEntity.getPropertyName() != null
              && !profilePropertySettingEntity.getPropertyName().isBlank()
              || profileProperty.isMultiValued())) {
        Map<String, String> childrenMap = new HashMap<>();
        if (profilePropertySettingEntity.getPropertyName() != null) {
          childrenMap.put("key", profilePropertySettingEntity.getPropertyName());
        }
        childrenMap.put("value", profilePropertySettingEntity.getValue());
        maps.add(childrenMap);
      }
    });
    return maps;
  }

  /**
   * Checks a value before anything is written: SOC_IDENTITY_PROPERTIES.VALUE
   * holds {@value ProfilePropertyValueUtil#MAX_STORED_VALUE_LENGTH} characters,
   * counted on the stored form by
   * {@link ProfilePropertyValueUtil#storedLength(Object)}, and no text column
   * of PostgreSQL holds U+0000. U+0000 is refused by the column for a single
   * value and by rule for a list: org.json escapes it, so a list holding it
   * would be stored.
   *
   * @param  propertyName the property's technical name
   * @param  value        the text or the list of maps to write
   * @return              the 400 message naming the property, or null when the
   *                      value can be stored
   */
  private String checkStorableValue(String propertyName, Object value) {
    if (value == null) {
      return null;
    }
    boolean holdsNul = value instanceof List<?> list ? list.stream()
                                                          .filter(Map.class::isInstance)
                                                          .flatMap(entry -> ((Map<?, ?>) entry).values().stream())
                                                          .anyMatch(v -> StringUtils.contains(String.valueOf(v), NUL))
                                                     : StringUtils.contains(String.valueOf(value), NUL);
    if (holdsNul) {
      return propertyName + ":INVALID_VALUE";
    }
    return ProfilePropertyValueUtil.storedLength(value) > ProfilePropertyValueUtil.MAX_STORED_VALUE_LENGTH ? propertyName
        + ":TOO_LONG" : null;
  }

  /**
   * Sends the code that confirms an email change to the new address, once the
   * code sent to the current address is given and valid, the new address is
   * valid and no other user of this platform has it: the change then takes
   * effect with both codes only, so it proves that the user reads the mail of
   * the account and receives mail at the new address. No code goes to a new
   * address before the current one is proven. The send lock of the user is
   * taken first, on every request whose current code is valid, refused ones
   * included, and holds whatever the address.
   */
  @POST
  @Path("{id}/email/otp")
  @RolesAllowed("users")
  @Operation(summary = "Sends the code confirming an email change to the new address", method = "POST", description = "This can only be done by the logged in user.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "204", description = "Code sent"),
    @ApiResponse(responseCode = "400", description = "Missing or wrong code of the current address, or invalid email address"),
    @ApiResponse(responseCode = "401", description = "Not the logged in user, or the address is used by another user"),
    @ApiResponse(responseCode = "403", description = "The account is synchronized from a directory, its email can't be changed here"),
    @ApiResponse(responseCode = "429", description = "A request was made less than the send interval ago, retry later") })
  public Response sendEmailChangeOtpCode(@Context
  HttpServletRequest request,
                                         @Parameter(description = "User name", required = true)
                                         @PathParam("id")
                                         String username,
                                         @Parameter(description = "The new email address", required = true)
                                         @FormParam("email")
                                         String email,
                                         @Parameter(description = "Code sent to the current email address", required = true)
                                         @FormParam("currentOtpCode")
                                         String currentOtpCode) throws Exception {
    if (!StringUtils.equals(getCurrentUser(), username)) {
      return Response.status(Status.UNAUTHORIZED).build();
    }
    if (isExternalStoreUser(username)) {
      return Response.status(Status.FORBIDDEN).build();
    }
    EmailChangeOtpPlugin emailChangeOtpPlugin = getEmailChangeOtpPlugin();
    if (emailChangeOtpPlugin == null) {
      LOG.warn("No OTP method '{}' is registered: the email change code of user {} cannot be sent",
               EmailChangeOtpPlugin.NAME,
               username);
      return Response.serverError().build();
    }
    Response currentCodeRefusal = checkCurrentEmailCode(username, currentOtpCode);
    if (currentCodeRefusal != null) {
      return currentCodeRefusal;
    }
    Locale locale = request == null ? Locale.ENGLISH : request.getLocale();
    try {
      // the address is checked under the send lock, so that its refusals are
      // rate-limited like a send
      Response refusal = emailChangeOtpPlugin.generateOtpCode(username,
                                                              email,
                                                              address -> checkNewEmail(username, address, locale));
      return refusal == null ? Response.noContent().build() : refusal;
    } catch (IllegalStateException e) {
      return Response.status(429).build();
    }
  }

  private Response checkNewEmail(String username, String email, Locale locale) throws Exception {
    String errorMessage = EMAIL_VALIDATOR.validate(locale, email);
    if (StringUtils.isNotBlank(errorMessage)) {
      return Response.status(Response.Status.BAD_REQUEST).entity(EMAIL_MSG_PREFIX + errorMessage).build();
    }
    if (isEmailAlreadyExists(username, email)) {
      return Response.status(Response.Status.UNAUTHORIZED).entity("EMAIL:ALREADY_EXISTS").build();
    }
    return null;
  }

  @DELETE
  @Path("{id}")
  @RolesAllowed("users")
  @Operation(summary = "Deletes a specific user by user name", method = "DELETE", description = "This deletes the user if the authenticated user is in the /platform/administrators group.")
  public Response deleteUserById(
                                 @Context
                                 UriInfo uriInfo,
                                 @Context
                                 HttpServletRequest request,
                                 @Parameter(description = "User name", required = true)
                                 @PathParam("id")
                                 String id,
                                 @Parameter(description = "Asking for a full representation of a specific subresource if any")
                                 @QueryParam("expand")
                                 String expand) throws Exception {
    // Check permission of current user
    if (!RestUtils.isMemberOfAdminGroup()) {
      throw new WebApplicationException(Response.Status.FORBIDDEN);
    }
    if (!UserAccountConfirmation.isConfirmed(request)) {
      return UserAccountConfirmation.otpRequired();
    }
    // an admin never deletes the account being used to perform the deletion
    if (StringUtils.equals(id, getCurrentUser())) {
      throw new WebApplicationException(Response.Status.BAD_REQUEST);
    }
    UserHandler userHandler = organizationService.getUserHandler();
    User user = userHandler.findUserByName(id, UserStatus.ANY);
    if (user == null) {
      throw new WebApplicationException(Response.Status.BAD_REQUEST);
    }
    // an externally synchronized account (LDAP) can't be deleted from here:
    // the directory would recreate the user at the next synchronization while
    // the social identity would stay deleted
    if (!user.isInternalStore()) {
      throw new WebApplicationException(Response.Status.FORBIDDEN);
    }

    Identity identity = identityManager.getOrCreateUserIdentity(id);
    if (identity == null) {
      throw new WebApplicationException(Response.Status.BAD_REQUEST);
    }
    // a deleted account is firstly deactivated: an account deleted by an
    // admin while still active must never keep surfacing as enabled
    identityManager.processEnabledIdentity(id, false);
    // The user is removed first, notifying the user deletion listeners: some
    // of them resolve the social identity by username while the user still
    // exists, which would restore an identity deleted beforehand
    userHandler.removeUser(id, true);
    identityManager.hardDeleteIdentity(identity);
    identity.setDeleted(true);
    identity.setEnable(false);
    // deletes the stored tokens of the account, under its stored name
    cookieTokenService.deleteTokensOfUser(user.getUserName());
    //
    return EntityBuilder.getResponse(EntityBuilder.buildEntityProfile(identity.getProfile(), uriInfo.getPath(), expand),
                                     uriInfo,
                                     RestUtils.getJsonMediaType(),
                                     Response.Status.OK);
  }

  @PUT
  @Path("{id}")
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("users")
  @Operation(summary = "Updates a specific user by user name", method = "PUT", description = "This updates the user if he is the authenticated user.")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "User updated"),
    @ApiResponse(responseCode = "400", description = "Unknown user, or a first or last name that breaks the name rule: the body holds the refusal, prefixed by FIRSTNAME: or LASTNAME:"),
    @ApiResponse(responseCode = "401", description = "A first or last name the administrator made non-editable is changed"),
    @ApiResponse(responseCode = "403", description = "The user is not the authenticated user") })
  public Response updateUserById(
                                 @Context
                                 HttpServletRequest request,
                                 @Context
                                 UriInfo uriInfo,
                                 @Parameter(description = "User name", required = true)
                                 @PathParam("id")
                                 String id,
                                 @Parameter(description = "Asking for a full representation of a specific subresource if any")
                                 @QueryParam("expand")
                                 String expand,
                                 @RequestBody(description = "User object to be updated, ex:<br />" +
                                     "{<br />\"username\": \"john\"," +
                                     "<br />\"password\": \"gtngtn\"," +
                                     "<br />\"firstname\": \"John\"," +
                                     "<br />\"lastname\": \"Smith\"<br />}", required = true)
                                 UserEntity model) throws Exception {
    UserHandler userHandler = organizationService.getUserHandler();
    User user = userHandler.findUserByName(id);
    if (user == null) {
      throw new WebApplicationException(Response.Status.BAD_REQUEST);
    }
    // Check if the current user is the authenticated user
    if (!ConversationState.getCurrent().getIdentity().getUserId().equals(id)) {
      throw new WebApplicationException(Response.Status.FORBIDDEN);
    }
    if (isNonEditableChange(Profile.FIRST_NAME, user.getFirstName(), model.getFirstname(), id)
        || isNonEditableChange(Profile.LAST_NAME, user.getLastName(), model.getLastname(), id)) {
      return Response.status(Status.UNAUTHORIZED).build();
    }

    // The names checked are those fillUserFromModel changes: a name it ignores,
    // null or empty, and a name sent back as stored are not checked, so that an
    // account whose name predates the rule stays editable until that name changes
    Locale locale = request == null ? Locale.ENGLISH : request.getLocale();
    if (StringUtils.isNotEmpty(model.getFirstname()) && !model.getFirstname().equals(user.getFirstName())) {
      String errorMessage = FIRSTNAME_VALIDATOR.validate(locale, model.getFirstname());
      if (StringUtils.isNotBlank(errorMessage)) {
        return Response.status(Response.Status.BAD_REQUEST).entity(FIRSTNAME_MSG_PREFIX + errorMessage).build();
      }
    }
    if (StringUtils.isNotEmpty(model.getLastname()) && !model.getLastname().equals(user.getLastName())) {
      String errorMessage = LASTNAME_VALIDATOR.validate(locale, model.getLastname());
      if (StringUtils.isNotBlank(errorMessage)) {
        return Response.status(Response.Status.BAD_REQUEST).entity(LASTNAME_MSG_PREFIX + errorMessage).build();
      }
    }

    fillUserFromModel(user, model);
    userHandler.saveUser(user, true);
    //
    return EntityBuilder.getResponse(EntityBuilder.buildEntityProfile(id, uriInfo.getPath(), expand),
                                     uriInfo,
                                     RestUtils.getJsonMediaType(),
                                     Response.Status.OK);
  }

  @PATCH
  @Path("onboard/{id}")
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("users")
  @Operation(summary = "Send onBoarding email to a specific user",
             method = "PATCH",
             description = "Sends the onboarding email to a user, in the user's preferred language, with the message"
                 + " the administrator wrote above the link when the body carries one: HTML, sanitized, its text"
                 + " 500 characters at most")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Email sent"),
      @ApiResponse(responseCode = "400", description = "Unknown user, or message too long: MESSAGE:TOO_LONG"),
      @ApiResponse(responseCode = "500", description = "The email could not be sent: ONBOARDING:SEND_FAILED"),
  })
  public Response sendOnBoardingEmail(@Context
  HttpServletRequest request,
                                      @Parameter(description = "User name", required = true)
                                      @PathParam("id")
                                      String id,
                                      @RequestBody(description = "The message shown above the link, optional")
                                      OnboardingEmailEntity onboardingEmail) throws Exception {
    if (!RestUtils.isMemberOfAdminGroup()) {
      throw new WebApplicationException(Response.Status.FORBIDDEN);
    }
    // The message is the rich editor's HTML: sanitized here, its text
    // counted, so that the email carries only what the editor offers
    String message = onboardingEmail == null || StringUtils.isBlank(onboardingEmail.getMessage()) ? null
                                                                                                   : HTMLSanitizer.sanitize(onboardingEmail.getMessage());
    if (message != null && Jsoup.parse(message).text().length() > OnboardingEmailEntity.MESSAGE_MAX_LENGTH) {
      return Response.status(Response.Status.BAD_REQUEST).entity(MESSAGE_TOO_LONG).build();
    }
    if (message != null && StringUtils.isBlank(Jsoup.parse(message).text())) {
      message = null;
    }
    UserHandler userHandler = organizationService.getUserHandler();
    User user = userHandler.findUserByName(id);
    if (user == null) {
      throw new WebApplicationException(Response.Status.BAD_REQUEST);
    }
    String url = getUrl(request);
    if (!sendOnBoardingEmail((UserImpl) user, new StringBuilder(url), message)) {
      return Response.serverError().entity(ONBOARDING_SEND_FAILED).build();
    }
    return Response.ok().build();
  }

  @PATCH
  @Path("bulk/{action}")
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("users")
  @Operation(summary = "Make action on list of users", method = "PATCH", description = "This will realize the action on the list of users if possible")
  public Response bulk(@Context
  HttpServletRequest request,
                       @Parameter(description = "Action", required = true)
                       @PathParam("action")
                       String action,
                       @Parameter(description = "User List", required = true)
                       List<String> users) throws Exception {

    if (!RestUtils.isMemberOfAdminGroup()) {
      throw new WebApplicationException(Response.Status.FORBIDDEN);
    }
    // Enabling is guarded like disabling: an unattended session could
    // otherwise re-enable an account it holds the credentials of
    if ((BULK_ENABLE.equals(action) || BULK_DISABLE.equals(action)) && !UserAccountConfirmation.isConfirmed(request)) {
      return UserAccountConfirmation.otpRequired();
    }
    String currentUsername = request.getRemoteUser();
    List<String> updatedUsers = new ArrayList<>();
    switch (action) {
    case "onboard":
      String url = getUrl(request);
      for (String username : users) {
        onboardUser(username, updatedUsers, url);
      }
      break;
    case BULK_ENABLE:
      for (String username : users) {
        enableUser(username, updatedUsers);
      }
      break;
    case BULK_DISABLE:
      for (String username : users) {
        disableUser(username, updatedUsers, currentUsername);
      }
      break;
    default:
      return Response.status(Response.Status.BAD_REQUEST).entity("Not Supported Action").build();
    }
    return Response.ok(updatedUsers).build();
  }

  @GET
  @Path("{id}/connections")
  @RolesAllowed("users")
  @Operation(summary = "Gets connections of a specific user", method = "GET", description = "This can only be done by the logged in user.")
  public Response getConnectionsOfUser(
                                       @Context
                                       UriInfo uriInfo,
                                       @Parameter(description = "User name", required = true)
                                       @PathParam("id")
                                       String id,
                                       @Parameter(description = "User name information to filter, ex: user name, last name, first name or full name", required = false)
                                       @QueryParam("q")
                                       String q,
                                       @Parameter(description = "Returning the number of connections or not")
                                       @Schema(defaultValue = "false")
                                       @QueryParam("returnSize")
                                       boolean returnSize,
                                       @Parameter(description = "Asking for a full representation of a specific subresource if any", required = false)
                                       @QueryParam("expand")
                                       String expand) throws Exception {
    Identity target = identityManager.getOrCreateUserIdentity(id);
    if (target == null) {
      throw new WebApplicationException(Response.Status.BAD_REQUEST);
    }

    int limit = RestUtils.getLimit(uriInfo);
    int offset = RestUtils.getOffset(uriInfo);

    List<DataEntity> profileInfos = new ArrayList<>();
    ProfileFilter profileFilter = new ProfileFilter();
    profileFilter.setName(q);
    ListAccess<Identity> listAccess = relationshipManager.getConnectionsByFilter(target, profileFilter);
    Identity[] identities = listAccess.load(offset, limit);
    for (Identity identity : identities) {
      ProfileEntity profileInfo = EntityBuilder.buildEntityProfile(identity.getProfile(), uriInfo.getPath(), expand);
      //
      profileInfos.add(profileInfo.getDataEntity());
    }
    CollectionEntity collectionUser = new CollectionEntity(profileInfos, EntityBuilder.USERS_TYPE, offset, limit);
    if (returnSize) {
      collectionUser.setSize(listAccess.getSize());
    }
    return EntityBuilder.getResponse(collectionUser, uriInfo, RestUtils.getJsonMediaType(), Response.Status.OK);
  }

  @GET
  @Path("connections/invitations")
  @RolesAllowed("users")
  @Operation(summary = "Gets received invitations of current user", method = "GET", description = "This can only be done by the logged in user.")
  public Response getInvitationsOfUser(
                                       @Context
                                       UriInfo uriInfo,
                                       @Parameter(description = "Returning the number of connections or not")
                                       @Schema(defaultValue = "false")
                                       @QueryParam("returnSize")
                                       boolean returnSize,
                                       @Parameter(description = "Asking for a full representation of a specific subresource if any", required = false)
                                       @QueryParam("expand")
                                       String expand) throws Exception {
    String currentUser = ConversationState.getCurrent().getIdentity().getUserId();
    Identity target = identityManager.getOrCreateUserIdentity(currentUser);
    if (target == null) {
      throw new WebApplicationException(Response.Status.BAD_REQUEST);
    }

    int limit = RestUtils.getLimit(uriInfo);
    int offset = RestUtils.getOffset(uriInfo);

    List<DataEntity> profileInfos = new ArrayList<>();
    ListAccess<Identity> listAccess = relationshipManager.getIncomingWithListAccess(target);
    Identity[] identities = listAccess.load(offset, limit);
    for (Identity identity : identities) {
      ProfileEntity profileInfo = EntityBuilder.buildEntityProfile(identity.getProfile(), uriInfo.getPath(), expand);
      //
      profileInfos.add(profileInfo.getDataEntity());
    }
    CollectionEntity collectionUser = new CollectionEntity(profileInfos, EntityBuilder.USERS_TYPE, offset, limit);
    if (returnSize) {
      collectionUser.setSize(listAccess.getSize());
    }
    return EntityBuilder.getResponse(collectionUser, uriInfo, RestUtils.getJsonMediaType(), Response.Status.OK);
  }

  @GET
  @Path("connections/pending")
  @Operation(summary = "Gets received invitations of current user", method = "GET", description = "This can only be done by the logged in user.")
  public Response getPendingOfUser(
                                   @Context
                                   UriInfo uriInfo,
                                   @Parameter(description = "Returning the number of connections or not")
                                   @Schema(defaultValue = "false")
                                   @QueryParam("returnSize")
                                   boolean returnSize,
                                   @Parameter(description = "Asking for a full representation of a specific subresource if any", required = false)
                                   @QueryParam("expand")
                                   String expand) throws Exception {
    String currentUser = ConversationState.getCurrent().getIdentity().getUserId();
    Identity target = identityManager.getOrCreateUserIdentity(currentUser);
    if (target == null) {
      throw new WebApplicationException(Response.Status.BAD_REQUEST);
    }

    int limit = RestUtils.getLimit(uriInfo);
    int offset = RestUtils.getOffset(uriInfo);

    List<DataEntity> profileInfos = new ArrayList<>();
    ListAccess<Identity> listAccess = relationshipManager.getOutgoing(target);
    Identity[] identities = listAccess.load(offset, limit);
    for (Identity identity : identities) {
      ProfileEntity profileInfo = EntityBuilder.buildEntityProfile(identity.getProfile(), uriInfo.getPath(), expand);
      //
      profileInfos.add(profileInfo.getDataEntity());
    }
    CollectionEntity collectionUser = new CollectionEntity(profileInfos, EntityBuilder.USERS_TYPE, offset, limit);
    if (returnSize) {
      collectionUser.setSize(listAccess.getSize());
    }
    return EntityBuilder.getResponse(collectionUser, uriInfo, RestUtils.getJsonMediaType(), Response.Status.OK);
  }

  /**
   * @deprecated since 7.3.0, use {@code GET /social/rest/users/{username}/spaces}
   *             (io.meeds.social.space.rest.UserSpacesRest) instead: it applies the
   *             viewer's visibility rules in the Service layer and takes the scope
   *             (common spaces or all visible spaces) as a parameter. Kept for the
   *             integrations that still call it; not scheduled for removal yet.
   */
  @Deprecated
  @DeprecatedAPI(value = "Use GET /social/rest/users/{username}/spaces (io.meeds.social.space.rest.UserSpacesRest) instead", insist = true)
  @GET
  @Path("{id}/spaces")
  @RolesAllowed("users")
  @Operation(summary = "Gets spaces of a specific user", method = "GET", deprecated = true, description = "Deprecated: use GET /social/rest/users/{username}/spaces. This returns the spaces of the given user to the authenticated user when they are the given user, the super user or in a confirmed relationship with the given user. For a connection, the listing is restricted to what that connection may see: hidden spaces they are not a member of are left out, and an external connection receives the spaces it has in common with the given user only. A deleted user yields 404; an unknown username keeps answering 400, as this operation always has, for compatibility with existing integrations. An explicit limit is capped at 500.")
  public Response getSpacesOfUser(
                                  @Context
                                  UriInfo uriInfo,
                                  @Parameter(description = "User name", required = true)
                                  @PathParam("id")
                                  String id,
                                  @Parameter(description = "Offset")
                                  @Schema(defaultValue = "0")
                                  @QueryParam("offset")
                                  int offset,
                                  @Parameter(description = "Limit")
                                  @Schema(defaultValue = "20")
                                  @QueryParam("limit")
                                  int limit,
                                  @Parameter(description = "Returning the number of spaces or not")
                                  @Schema(defaultValue = "false")
                                  @QueryParam("returnSize")
                                  boolean returnSize,
                                  @Parameter(description = "Asking for a full representation of a specific subresource, ex: <em>members</em> or <em>managers</em>")
                                  @QueryParam("expand")
                                  String expand) throws Exception {

    offset = offset > 0 ? offset : RestUtils.getOffset(uriInfo);
    // An explicit limit is bounded like the implicit one: the listing below is
    // served from a first-page cache keyed on the limit, so an unbounded value
    // would multiply its entries
    limit = limit > 0 ? Math.min(limit, RestUtils.HARD_LIMIT) : RestUtils.getLimit(uriInfo);

    Identity target = identityManager.getOrCreateUserIdentity(id);
    // Deliberately kept in front of the Service gate (eXIP note 50524, decision
    // D3 - existing behaviour preserved): an unknown username has always
    // answered 400 here, and turning it into the Service's 404 would change a
    // live integrator-facing contract. A deleted user, which this check lets
    // through, answers 404 from the Service below. The asymmetry is documented
    // on the operation and recorded as a confirmed divergence in the spec.
    if (target == null) {
      throw new WebApplicationException(Response.Status.BAD_REQUEST);
    }
    // Who may ask is decided in the Service (eXIP note 50524, Security): the
    // profile owner, the super user or a confirmed connection of the owner.
    // This layer only maps the outcome to a status
    String authenticatedUser = ConversationState.getCurrent().getIdentity().getUserId();
    try {
      spaceService.checkUserSpacesAccess(authenticatedUser, id);
    } catch (ObjectNotFoundException e) {
      throw new WebApplicationException(Response.Status.NOT_FOUND);
    } catch (IllegalAccessException e) {
      throw new WebApplicationException(Response.Status.FORBIDDEN);
    }

    // What they receive is decided once, in SpaceService.getUserSpaces: a
    // connection no longer gets the hidden spaces they are not a member of
    // (eXIP note 50524, Security, point O1). The super user keeps the
    // unfiltered listing this operation has always documented.
    List<Space> spaces;
    int size;
    if (userACL.getSuperUser().equals(authenticatedUser)) {
      ListAccess<Space> listAccess = spaceService.getMemberSpaces(id);
      spaces = Arrays.asList(listAccess.load(offset, limit));
      size = returnSize ? listAccess.getSize() : 0;
    } else {
      try {
        spaces = spaceService.getUserSpaces(authenticatedUser, id, UserSpacesScope.ALL, offset, limit);
        size = returnSize ? spaceService.countUserSpaces(authenticatedUser, id, UserSpacesScope.ALL) : 0;
      } catch (ObjectNotFoundException e) {
        throw new WebApplicationException(Response.Status.NOT_FOUND);
      }
    }
    List<DataEntity> spaceInfos = new ArrayList<>();
    for (Space space : spaces) {
      SpaceEntity spaceInfo = EntityBuilder.buildEntityFromSpace(space, id, uriInfo.getPath(), expand);
      spaceInfos.add(spaceInfo.getDataEntity());
    }
    CollectionEntity collectionSpace = new CollectionEntity(spaceInfos, EntityBuilder.SPACES_TYPE, offset, limit);
    if (returnSize) {
      collectionSpace.setSize(size);
    }

    return EntityBuilder.getResponse(collectionSpace, uriInfo, RestUtils.getJsonMediaType(), Response.Status.OK);
  }

  /**
   * @deprecated since 7.3.0, use {@code GET /social/rest/users/{username}/spaces?scope=COMMON}
   *             (io.meeds.social.space.rest.UserSpacesRest) instead, which lists the
   *             spaces shared between the authenticated user and the given profile
   *             with the visibility rules applied in the Service layer. Kept for the
   *             integrations that still call it; not scheduled for removal yet.
   */
  @Deprecated
  @DeprecatedAPI(value = "Use GET /social/rest/users/{username}/spaces?scope=COMMON (io.meeds.social.space.rest.UserSpacesRest) instead", insist = true)
  @GET
  @Path("{userId}/spaces/{profileId}")
  @RolesAllowed("users")
  @Operation(summary = "Gets commons spaces of current user", method = "GET", deprecated = true, description = "Deprecated: use GET /social/rest/users/{username}/spaces?scope=COMMON. This returns a list of commons spaces in the following cases: <br/><ul><li>the given user is the authenticated user</li><li>the authenticated user is the super user</li></ul>")
  public Response getCommonSpacesOfUser(
                                        @Context
                                        UriInfo uriInfo,
                                        @Parameter(description = "User Id", required = true)
                                        @PathParam("userId")
                                        String userId,
                                        @Parameter(description = "Profile Id", required = true)
                                        @PathParam("profileId")
                                        String profileId,
                                        @Parameter(description = "Offset")
                                        @Schema(defaultValue = "0")
                                        @QueryParam("offset")
                                        int offset,
                                        @Parameter(description = "Limit")
                                        @Schema(defaultValue = "20")
                                        @QueryParam("limit")
                                        int limit,
                                        @Parameter(description = "Returning the number of spaces or not")
                                        @Schema(defaultValue = "false")
                                        @QueryParam("returnSize")
                                        boolean returnSize,
                                        @Parameter(description = "Asking for a full representation of a specific subresource, ex: <em>members</em> or <em>managers</em>")
                                        @QueryParam("expand")
                                        String expand) throws Exception {

    offset = offset > 0 ? offset : RestUtils.getOffset(uriInfo);
    limit = limit > 0 ? limit : RestUtils.getLimit(uriInfo);

    Identity currentUser = identityManager.getOrCreateUserIdentity(userId);
    Identity userProfile = identityManager.getOrCreateUserIdentity(profileId);
    // Check if the current user and profile user exists
    if (currentUser == null || userProfile == null) {
      throw new WebApplicationException(Response.Status.BAD_REQUEST);
    }

    // Check permission of authenticated user : he must be an admin or he is the
    // given user
    String authenticatedUser = ConversationState.getCurrent().getIdentity().getUserId();
    if (!userACL.getSuperUser().equals(authenticatedUser) && !authenticatedUser.equals(userId)) {
      throw new WebApplicationException(Response.Status.FORBIDDEN);
    }

    ListAccess<Space> commonSpacesAccessList = spaceService.getCommonSpaces(userId, profileId);

    List<DataEntity> commonSpaceInfos = Arrays.stream(commonSpacesAccessList.load(offset, limit))
                                              .map(space -> EntityBuilder.buildEntityFromSpace(space,
                                                                                               userId,
                                                                                               uriInfo.getPath(),
                                                                                               expand)
                                                                         .getDataEntity())
                                              .toList();
    CollectionEntity collectionSpace = new CollectionEntity(commonSpaceInfos, EntityBuilder.SPACES_TYPE, offset, limit);
    if (returnSize) {
      collectionSpace.setSize(commonSpacesAccessList.getSize());
    }
    return EntityBuilder.getResponse(collectionSpace, uriInfo, RestUtils.getJsonMediaType(), Response.Status.OK);
  }

  @POST
  @Produces(MediaType.APPLICATION_JSON)
  @Path("csv")
  @RolesAllowed("administrators")
  @Operation(summary = "Import users using CSV file", description = "Import users using CSV file that has a header defining user fields names." +
      "exemple of first line of CSV file: userName,firstName,lastName,password,email,groups,aboutMe,timeZone,company,position", method = "POST")
  public Response importUsers(@Context
  HttpServletRequest request,
                              @Parameter(description = "CSV File uploadId retrieved after uploading", required = true)
                              @FormParam("uploadId")
                              String uploadId,
                              @Parameter(description = "Get processing progress percentage of imported file")
                              @Schema(defaultValue = "false")
                              @FormParam("progress")
                              boolean progress,
                              @Parameter(description = "Whether clean file after processing or not")
                              @Schema(defaultValue = "false")
                              @FormParam("clean")
                              boolean clean,
                              @Parameter(description = "Whether process importing users in a sync or async way of current request")
                              @Schema(defaultValue = "false")
                              @FormParam("sync")
                              boolean sync) {
    if (StringUtils.isBlank(uploadId)) {
      return Response.status(Response.Status.BAD_REQUEST).entity("UPLOAD_ID:MANDATORY").build();
    }
    // Starting an import updates existing accounts: names, email, enabled
    // flag, profile properties and group memberships
    if (!clean && !progress && !UserAccountConfirmation.isConfirmed(request)) {
      return UserAccountConfirmation.otpRequired();
    }

    Locale locale = request.getLocale();
    String url = getUrl(request);
    if (clean) {
      userImportService.cleanUsersImportResult(uploadId);
      return Response.noContent().build();
    } else if (progress) {
      UserImportResult importResult = userImportService.getUsersImportResult(uploadId);
      if (importResult == null) {
        return Response.status(Response.Status.NOT_FOUND).entity(UPLOAD_ID_PROGRESS_NOT_FOUND).build();
      } else {
        return Response.ok(importResult).build();
      }
    } else {
      try {
        // The session of the request goes on when the import changes the
        // email of the caller's own account, as the other screens keep it
        userImportService.importUsers(uploadId,
                                      request.getRemoteUser(),
                                      locale,
                                      url,
                                      sync,
                                      getSessionId(request));
        return Response.noContent().build();
      } catch (IllegalArgumentException e) {
        return Response.status(Response.Status.BAD_REQUEST).entity(e.getMessage()).build();
      } catch (Exception e) {
        LOG.warn("Error while importing users", e);
        return Response.status(Response.Status.INTERNAL_SERVER_ERROR).entity(e.getMessage()).build();
      }
    }
  }

  @GET
  @Path("userCardSettings")
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("users")
  @Operation(summary = "Gets the field settings of a user card", description = "Gets the field settings of a user card", method = "GET")
  @ApiResponses(value = {
    @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "Invalid query input"),
    @ApiResponse(responseCode = "401", description = "User does not have permissions to get it"),
    @ApiResponse(responseCode = "404", description = "Setting does not exist"),
    @ApiResponse(responseCode = "500", description = "Internal server error") })
  public Response getUserCardSettings(@Context
  Request request) {

    SettingValue<?> userCardFirstFieldSetting = settingService.get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                                   new Scope(Scope.GLOBAL.getName(), USER_CARD_SETTINGS),
                                                                   "UserCardFirstFieldSetting");
    SettingValue<?> userCardSecondFieldSetting = settingService.get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                                    new Scope(Scope.GLOBAL.getName(), USER_CARD_SETTINGS),
                                                                    "UserCardSecondFieldSetting");
    SettingValue<?> userCardThirdFieldSetting = settingService.get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                                   new Scope(Scope.GLOBAL.getName(), USER_CARD_SETTINGS),
                                                                   "UserCardThirdFieldSetting");
    SettingValue<?> userDisplayedPhoneFieldSetting = settingService.get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                                    new Scope(Scope.GLOBAL.getName(), USER_CARD_SETTINGS),
                                                                    "UserDisplayedPhonePropertySetting");
    SettingValue<?> userDisplayedEmailFieldSetting = settingService.get(org.exoplatform.commons.api.settings.data.Context.GLOBAL,
                                                                     new Scope(Scope.GLOBAL.getName(), USER_CARD_SETTINGS),
                                                                     "UserDisplayedEmailPropertySetting");
    Map<String, Object> userCardSettings = new HashMap<>();
    if (userCardFirstFieldSetting != null) {
      userCardSettings.put(FIRST_USER_FIELD, userCardFirstFieldSetting.getValue());
    } else {
      userCardSettings.put(FIRST_USER_FIELD, "position");
    }
    if (userCardSecondFieldSetting != null) {
      userCardSettings.put(SECOND_USER_FIELD, userCardSecondFieldSetting.getValue());
    } else {
      userCardSettings.put(SECOND_USER_FIELD, "team");
    }
    if (userCardThirdFieldSetting != null) {
      userCardSettings.put(THIRD_USER_FIELD, userCardThirdFieldSetting.getValue());
    } else {
      userCardSettings.put(THIRD_USER_FIELD, "city");
    }
    if (userDisplayedPhoneFieldSetting != null) {
      userCardSettings.put(USER_DISPLAYED_PHONE, userDisplayedPhoneFieldSetting.getValue());
    }
    if (userDisplayedEmailFieldSetting != null) {
      userCardSettings.put(USER_DISPLAYED_EMAIL, userDisplayedEmailFieldSetting.getValue());
    }

    String eTagValue = String.valueOf(Objects.hash(userCardSettings.get(FIRST_USER_FIELD),
                                                   userCardSettings.get(SECOND_USER_FIELD),
                                                   userCardSettings.get(THIRD_USER_FIELD),
                                                   userCardSettings.get(USER_DISPLAYED_PHONE),
                                                   userCardSettings.get(USER_DISPLAYED_EMAIL)));
    EntityTag eTag = new EntityTag(eTagValue, true);
    Response.ResponseBuilder builder = request.evaluatePreconditions(eTag);
    if (builder == null) {
      builder = Response.ok(new JSONObject(userCardSettings).toString(), MediaType.APPLICATION_JSON);
      builder.tag(eTag);
      builder.cacheControl(CACHE_CONTROL);
    }
    return builder.build();
  }

  private void updateProfilePropertyVisibility(Identity userIdentity, ProfilePropertySettingEntity profileProperty) {
    if (profileProperty.isToHide()) {
      profilePropertyService.hidePropertySetting(Long.parseLong(userIdentity.getId()), profileProperty.getId());
    } else if (profileProperty.isToShow()) {
      profilePropertyService.showPropertySetting(Long.parseLong(userIdentity.getId()), profileProperty.getId());
    }
  }

  private boolean isEmailAlreadyExists(String username, String email) throws Exception {
    Query query = new Query();
    query.setEmail(email);
    ListAccess<User> users = organizationService.getUserHandler().findUsersByQuery(query, UserStatus.ANY);
    int usersLength = users.getSize();
    return usersLength > 1 || (usersLength == 1 && !StringUtils.equals(users.load(0, 1)[0].getUserName(), username));
  }

  private void saveProfile(String username, Map<String, Object> profileProperties, String modifierUsername) throws IllegalAccessException,
                                                                                   ObjectNotFoundException {
    Identity userIdentity = getUserIdentity(username);
    if (userIdentity == null) {
      throw new ObjectNotFoundException("User identity of " + username + " wasn't found. It can be due to a disabled user.");
    } else {
      Profile profile = userIdentity.getProfile();

      Set<Entry<String, Object>> profileEntries = profileProperties.entrySet();
      for (Entry<String, Object> entry : profileEntries) {
        String name = entry.getKey();
        Object value = entry.getValue();
        String fieldName = ProfileEntity.getFieldName(name);
        updateProfileField(profile, fieldName, value, false, modifierUsername);
      }
      identityManager.updateProfile(profile, getCurrentUser(), true);
    }
  }

  private void fillUserFromModel(User user, UserEntity model) {
    if (model.getFirstname() != null && !model.getFirstname().isEmpty()) {
      user.setFirstName(model.getFirstname());
    }
    if (model.getLastname() != null && !model.getLastname().isEmpty()) {
      user.setLastName(model.getLastname());
    }
  }

  /**
   * @param email e-mail address to look up
   * @return the enabled user whose address is exactly the given one, ignoring
   *         case; null when none has it or when the address holds a wildcard
   */
  private User getUserByEmail(String email) {
    if (email == null || email.contains("*"))
      return null;
    try {
      Query query = new Query();
      query.setEmail(email);
      User[] users = organizationService.getUserHandler().findUsersByQuery(query).load(0, 10);
      return users[0] != null && email.equalsIgnoreCase(users[0].getEmail()) ? users[0] : null;
    } catch (Exception e) {
      return null;
    }
  }

  private Response.ResponseBuilder getDefaultAvatarBuilder() throws IOException {
    if (defaultUserAvatar == null) {
      InputStream is = PortalContainer.getInstance().getPortalContext().getResourceAsStream(PROFILE_DEFAULT_AVATAR_URL);
      if (is == null) {
        LOG.warn("Can't find default user avatar file in location {}", PROFILE_DEFAULT_AVATAR_URL);
        defaultUserAvatar = new byte[] {};
      } else {
        defaultUserAvatar = IOUtil.getStreamContentAsBytes(is);
      }
    }

    ResponseBuilder builder = Response.ok(new ByteArrayInputStream(defaultUserAvatar), IMAGE_PNG_MEDIA_TYPE);
    builder.lastModified(DEFAULT_IMAGES_LAST_MODIFED);
    EntityTag eTag = new EntityTag(String.valueOf(DEFAULT_IMAGES_HASH));
    builder.tag(eTag);
    return builder;
  }

  private Response.ResponseBuilder getDefaultBannerBuilder() throws IOException {
    if (defaultUserBanner == null) {
      InputStream is = PortalContainer.getInstance().getPortalContext().getResourceAsStream(PROFILE_DEFAULT_BANNER_URL);
      if (is == null) {
        LOG.warn("Can't find default user banner file in location {}", PROFILE_DEFAULT_BANNER_URL);
        defaultUserBanner = new byte[] {};
      } else {
        defaultUserBanner = IOUtil.getStreamContentAsBytes(is);
      }
    }

    ResponseBuilder builder = Response.ok(new ByteArrayInputStream(defaultUserBanner), IMAGE_PNG_MEDIA_TYPE);
    builder.lastModified(DEFAULT_IMAGES_LAST_MODIFED);
    EntityTag eTag = new EntityTag(String.valueOf(DEFAULT_IMAGES_HASH));
    builder.tag(eTag);
    return builder;
  }

  /**
   * Sends the onboarding email in the user's preferred language, the
   * platform's default one when none is stored, and stamps the enrollment
   * date only once the email was sent
   *
   * @return true when the email was sent
   */
  private boolean sendOnBoardingEmail(UserImpl user, StringBuilder url, String message) throws IllegalAccessException {
    Locale locale = getUserLocale(user.getUserName());
    boolean onBoardingEmailSent = passwordRecoveryService.sendOnboardingEmail(user, locale, url, message);
    if (onBoardingEmailSent) {
      Identity userIdentity = identityManager.getOrCreateUserIdentity(user.getUserName());
      Profile profile = userIdentity.getProfile();
      updateProfileField(profile, Profile.ENROLLMENT_DATE, String.valueOf(Calendar.getInstance().getTimeInMillis()), true,null);
    }
    return onBoardingEmailSent;
  }

  /**
   * Sets one property of a user profile, refusing the properties no client may
   * write: a non-editable property to a non-administrator, the external flag,
   * the account kind and the user name to anyone, and a property an account
   * kind keeps for administrators to a non-administrator on an account of
   * that kind.
   *
   * @param profile the profile to update
   * @param name the property name
   * @param value the property value, or the upload id of an avatar or a banner
   * @param save whether to save the profile once the property is set
   * @param modifierUsername the user who makes the change, null for a change
   *          made by the platform
   * @throws IllegalAccessException when the property may not be written by
   *           the modifier
   */
  @SneakyThrows
  private void updateProfileField(Profile profile,
                                  String name,
                                  Object value,
                                  boolean save,
                                  String modifierUsername) throws IllegalAccessException {
    accountKindService.checkPropertyUpdate(profile, name, modifierUsername);
    ProfilePropertySetting propertySetting = getPropertySetting(name);
    if (!canEdit(propertySetting, modifierUsername)) {
      throw new IllegalAccessException(String.format("Not allowed to update non modifiable field '%s'", name));
    } else if (propertySetting != null && !isAdministrator(modifierUsername)
        && changesNonEditableChild(propertySetting, profile, value)) {
      throw new IllegalAccessException(String.format("Not allowed to update a non modifiable sub-field of '%s'", name));
    } else if (Profile.EXTERNAL.equals(name)) {
      throw new IllegalAccessException("Not allowed to update EXTERNAL field");
    } else if (Profile.USERNAME.equals(name)) {
      throw new IllegalAccessException("Not allowed to update USERNAME field");
    } else if (Profile.AVATAR.equals(name) || Profile.BANNER.equals(name)) {
      UploadResource uploadResource = uploadService.getUploadResource(value.toString());
      if (uploadResource == null) {
        throw new IllegalStateException("No uploaded resource found with uploadId = " + value);
      }
      String storeLocation = uploadResource.getStoreLocation();
      try (FileInputStream inputStream = new FileInputStream(storeLocation)) {
        Attachment attachment = null;
        if (Profile.AVATAR.equals(name)) {
          attachment = new AvatarAttachment(null,
                                            uploadResource.getFileName(),
                                            uploadResource.getMimeType(),
                                            inputStream,
                                            System.currentTimeMillis());
          profile.setListUpdateTypes(Arrays.asList(UpdateType.AVATAR));
        } else {
          attachment = new BannerAttachment(null,
                                            uploadResource.getFileName(),
                                            uploadResource.getMimeType(),
                                            inputStream,
                                            System.currentTimeMillis());
          profile.setListUpdateTypes(Arrays.asList(UpdateType.BANNER));
        }
        profile.setProperty(name, attachment);
        if (save) {
          identityManager.updateProfile(profile, getCurrentUser(), true);
        }
      } finally {
        uploadService.removeUploadResource(value.toString());
      }
    } else {
      profile.setProperty(name, value);
      if (save) {
        identityManager.updateProfile(profile, getCurrentUser(), true);
      }
    }
  }

  /**
   * Looks the setting up among the stored settings: a by-name lookup would
   * cache a miss for every request-supplied name that is no setting
   */
  private ProfilePropertySetting getPropertySetting(String name) {
    List<ProfilePropertySetting> settings = profilePropertyService.getPropertySettings();
    return settings == null ? null
                            : settings.stream()
                                      .filter(setting -> StringUtils.equals(setting.getPropertyName(), name))
                                      .findFirst()
                                      .orElse(null);
  }

  private boolean canEdit(ProfilePropertySetting propertySetting, String modifierUsername) {
    return propertySetting == null || propertySetting.isEditable() || isAdministrator(modifierUsername);
  }

  private boolean isAdministrator(String username) {
    return username != null && userACL.getUserIdentity(username).isMemberOf(userACL.getAdminGroups());
  }

  /**
   * Whether a new first or last name differs from the stored one while its
   * setting is not editable by the modifier. An empty value is not written,
   * so it changes nothing.
   */
  private boolean isNonEditableChange(String name, String storedValue, String newValue, String modifierUsername) {
    return StringUtils.isNotEmpty(newValue) && !StringUtils.equals(storedValue, newValue)
           && !canEdit(getPropertySetting(name), modifierUsername);
  }

  /**
   * Whether writing a parent property changes what the profile shows for one
   * of its non-editable sub-fields: the parent's value replaces all its
   * sub-fields' entries at once, so each non-editable sub-field must keep the
   * values it shows, a blank entry counting as none, since a save drops it. A
   * sub-field shows its entries in the parent's value, or, with none, its own
   * top-level property, as the profile properties are built for display. An
   * entry's key names the sub-field by its setting's name, or by that name
   * without the parent's name and a dot before it. A text shaped as an array
   * is read back by the storage as entries, so it counts as a change.
   */
  private boolean changesNonEditableChild(ProfilePropertySetting parentSetting, Profile profile, Object newValue) {
    List<ProfilePropertySetting> settings = profilePropertyService.getPropertySettings();
    if (settings == null || parentSetting.getId() == null) {
      return false;
    }
    List<String> nonEditableChildNames = settings.stream()
                                                 .filter(setting -> parentSetting.getId().equals(setting.getParentId())
                                                                    && !setting.isEditable())
                                                 .map(ProfilePropertySetting::getPropertyName)
                                                 .toList();
    if (nonEditableChildNames.isEmpty()) {
      return false;
    } else if (newValue instanceof String text && text.startsWith("[") && text.endsWith("]")) {
      return true;
    }
    String keyPrefix = parentSetting.getPropertyName() + ".";
    Object storedValue = profile.getProperty(parentSetting.getPropertyName());
    return nonEditableChildNames.stream()
                                .anyMatch(childName -> !getShownValues(profile, storedValue, keyPrefix, childName)
                                                                                     .equals(getShownValues(profile, newValue, keyPrefix, childName)));
  }

  private List<String> getShownValues(Profile profile, Object parentValue, String keyPrefix, String childName) {
    List<String> values = getChildValues(parentValue, keyPrefix, childName);
    if (values.isEmpty() && profile.getProperty(childName) instanceof String value && StringUtils.isNotBlank(value)) {
      return List.of(value);
    }
    return values;
  }

  private List<String> getChildValues(Object parentValue, String keyPrefix, String childName) {
    if (!(parentValue instanceof List<?> entries)) {
      return Collections.emptyList();
    }
    return entries.stream()
                  .filter(Map.class::isInstance)
                  .map(entry -> (Map<?, ?>) entry)
                  .filter(entry -> isChildKey(Objects.toString(entry.get("key"), null), keyPrefix, childName))
                  .map(entry -> Objects.toString(entry.get("value"), null))
                  .filter(StringUtils::isNotBlank)
                  .sorted()
                  .toList();
  }

  private boolean isChildKey(String key, String keyPrefix, String childName) {
    return key != null && (childName.equals(key) || childName.equals(keyPrefix + key));
  }

  /**
   * Validates the code of an email change, always with the email change
   * method: the method a client names is ignored, so a code sent for another
   * flow never confirms an email change. The code was sent to the new address
   * ({@link #sendEmailChangeOtpCode(HttpServletRequest, String, String, String)})
   * and is validated bound to the address being set, so a code sent to one
   * address never confirms a change to another. The code sent to the current
   * address is validated first ({@link #checkCurrentEmailCode(String, String)}).
   * Both codes are consumed by
   * {@link #completeEmailChange(HttpServletRequest, String, String, String, String, String)} once
   * the change is written.
   */
  private Response checkEmail(String username,
                              String email,
                              String otpCode,
                              String currentOtpCode,
                              Locale locale) throws Exception {
    Response currentCodeRefusal = checkCurrentEmailCode(username, currentOtpCode);
    if (currentCodeRefusal != null) {
      return currentCodeRefusal;
    }
    if (StringUtils.isBlank(otpCode)) {
      return Response.status(Response.Status.BAD_REQUEST).entity("EMAIL:OTP_CODE_MANDATORY").build();
    }
    try {
      otpService.validateOtp(username, EmailChangeOtpPlugin.NAME, EmailChangeOtpPlugin.bindCode(otpCode, email));
    } catch (IllegalAccessException e) {
      return Response.status(Response.Status.BAD_REQUEST).entity("EMAIL:OTP_CODE_WRONG").build();
    }
    String errorMessage = EMAIL_VALIDATOR.validate(locale, email);
    if (StringUtils.isNotBlank(errorMessage)) {
      return Response.status(Response.Status.BAD_REQUEST).entity(EMAIL_MSG_PREFIX + errorMessage).build();
    }
    // Check if mail address is already used
    if (isEmailAlreadyExists(username, email)) {
      return Response.status(Response.Status.UNAUTHORIZED).entity("EMAIL:ALREADY_EXISTS").build();
    }
    return null;
  }

  /**
   * An account synchronized from a directory (LDAP) is not stored by the
   * platform: its email would be set back at the next synchronization, so it
   * is changed in the directory only
   */
  private boolean isExternalStoreUser(String username) throws Exception {
    User user = organizationService.getUserHandler().findUserByName(username, UserStatus.ANY);
    return user != null && !user.isInternalStore();
  }

  /**
   * The spaces of the given groups, a group that is no space's group dropped
   */
  private List<Space> getSpacesOfGroups(List<String> groupIds) {
    return groupIds.stream().map(spaceService::getSpaceByGroupId).filter(Objects::nonNull).toList();
  }

  /**
   * A page of the search without the given identity, whichever search serves
   * the filter: the page is read from the first result so that removing the
   * identity shifts no later page.
   */
  private Identity[] loadWithout(ListAccess<Identity> list, Identity excluded, int offset, int limit) throws Exception {
    int length = (int) Math.min(Integer.MAX_VALUE, (long) offset + limit + 1);
    return Arrays.stream(list.load(0, length))
                 .filter(identity -> identity != null && !excluded.getId().equals(identity.getId()))
                 .skip(offset)
                 .limit(limit)
                 .toArray(Identity[]::new);
  }

  /**
   * The size of the search without the given identity: the same search
   * restricted to that identity tells whether the size counts it
   */
  private int getSizeWithout(ListAccess<Identity> list, ProfileFilter filter, Identity excluded) throws Exception {
    ProfileFilter excludedOnlyFilter = filter.clone();
    excludedOnlyFilter.setRemoteIds(Collections.singletonList(excluded.getRemoteId()));
    int excludedCount = identityManager.getIdentitiesByProfileFilter(OrganizationIdentityProvider.NAME, excludedOnlyFilter, true)
                                       .getSize();
    return list.getSize() - excludedCount;
  }

  /**
   * The online members of the given spaces, each once, at most {@code limit}
   */
  private Identity[] getOnlineIdentitiesOfSpaces(String username, List<Space> spaces, int limit) {
    Map<String, Identity> identities = new LinkedHashMap<>();
    for (Space space : spaces) {
      for (Identity identity : getOnlineIdentitiesOfSpace(userStateService, username, space, limit)) {
        identities.putIfAbsent(identity.getId(), identity);
        if (identities.size() >= limit) {
          return identities.values().toArray(new Identity[0]);
        }
      }
    }
    return identities.values().toArray(new Identity[0]);
  }

  /**
   * Validates the code sent to the address of the account
   * ({@value #CURRENT_EMAIL_OTP_METHOD} method): an email change, and the send
   * of its code to a new address, need the proof that the user reads the mail
   * of the account, so a session alone never moves the account to another
   * mailbox.
   */
  private Response checkCurrentEmailCode(String username, String currentOtpCode) throws Exception {
    if (StringUtils.isBlank(currentOtpCode)) {
      return Response.status(Response.Status.BAD_REQUEST).entity("EMAIL:CURRENT_OTP_CODE_MANDATORY").build();
    }
    try {
      otpService.validateOtp(username, CURRENT_EMAIL_OTP_METHOD, currentOtpCode);
    } catch (IllegalAccessException e) {
      return Response.status(Response.Status.BAD_REQUEST).entity("EMAIL:CURRENT_OTP_CODE_WRONG").build();
    }
    return null;
  }

  /**
   * Once the change is written: consumes both codes, so that a later request
   * with them is refused, while a refused request burns nothing. Requests that
   * validated the same codes concurrently each write their change, and the last
   * write stands. Deletes the password reset links and the onboarding links of
   * the account, and its remember-me tokens, under its login as stored (a
   * password reset deletes the remember-me tokens and the links of its own
   * type), then restarts the transactions of the request, which commits what
   * the request wrote, and ends the sessions of the account, but the one of the
   * request when the account is the caller's own
   * ({@link #endSessionsOfAccount(HttpServletRequest, String)}), so that every
   * sign-in the former address allowed precedes the revocation; each step that
   * fails is logged and does not stop the others, but a failure to restart the
   * transactions of the request: it stops neither the end of the sessions, the
   * consumption of the codes nor the notice to the former address, since the
   * new address may be stored already, and reaches the caller as it was raised,
   * a failure of those steps being added to it as suppressed. A failure of the
   * commit itself does not reach this method: the identity store logs its own
   * and the request life cycle discards the database one. Then tells the former
   * address of the change when the address really changed.
   *
   * @param request the request of the change, whose HTTP session is the
   *          browser that made it and is kept when the account is the
   *          caller's own; none when the request has no session, which ends
   *          every session of the account
   */
  private void completeEmailChange(HttpServletRequest request,
                                   String username,
                                   String formerEmail,
                                   String email,
                                   String otpCode,
                                   String currentOtpCode) {
    String storedUsername = getStoredUsername(username);
    try {
      remindPasswordTokenService.deleteTokensByUsernameAndType(storedUsername, CookieTokenService.FORGOT_PASSWORD_TOKEN);
    } catch (Exception e) {
      LOG.warn("The password reset links of user {} could not be deleted after the email change", username, e);
    }
    try {
      onboardingTokenService.deleteTokensByUsernameAndType(storedUsername, CookieTokenService.ONBOARD_TOKEN);
    } catch (Exception e) {
      LOG.warn("The onboarding links of user {} could not be deleted after the email change", username, e);
    }
    try {
      cookieTokenService.deleteTokensByUsernameAndType(storedUsername, "");
    } catch (Exception e) {
      LOG.warn("The remember-me tokens of user {} could not be deleted after the email change", username, e);
    }
    RuntimeException restartFailure = null;
    try {
      RequestLifeCycle.restartTransaction();
    } catch (RuntimeException e) {
      restartFailure = e;
    } finally {
      endSessionsOfAccount(request, storedUsername);
    }
    try {
      consumeCodesAndTellFormerAddress(username, formerEmail, email, otpCode, currentOtpCode);
    } catch (RuntimeException e) {
      if (restartFailure == null) {
        throw e;
      }
      restartFailure.addSuppressed(e);
    }
    if (restartFailure != null) {
      throw restartFailure;
    }
  }

  /**
   * Consumes both codes of the change, then tells the former address of it
   * when the address really changed.
   *
   * @param username the login of the account
   * @param formerEmail the address of the account before the change
   * @param email the address of the account after the change
   * @param otpCode the code sent to the new address
   * @param currentOtpCode the code sent to the address of the account before
   *          the change
   */
  private void consumeCodesAndTellFormerAddress(String username,
                                                String formerEmail,
                                                String email,
                                                String otpCode,
                                                String currentOtpCode) {
    if (!otpService.consumeOtp(username, EmailChangeOtpPlugin.NAME, EmailChangeOtpPlugin.bindCode(otpCode, email))) {
      LOG.warn("The email change code of user {} was consumed by another request, or replaced by a newer code, "
          + "while this change was written", username);
    }
    if (!otpService.consumeOtp(username, CURRENT_EMAIL_OTP_METHOD, currentOtpCode)) {
      LOG.warn("The current address code of user {} was consumed by another request, or replaced by a newer code, "
          + "while this change was written", username);
    }
    if (StringUtils.isNotBlank(formerEmail) && !StringUtils.equalsIgnoreCase(formerEmail.trim(), StringUtils.trim(email))) {
      EmailChangeOtpPlugin emailChangeOtpPlugin = getEmailChangeOtpPlugin();
      if (emailChangeOtpPlugin != null) {
        emailChangeOtpPlugin.sendChangeNotice(username, formerEmail);
      }
    }
  }

  /**
   * Ends the sessions of the account, given its login as stored. The session
   * of the request goes on only when the account is the caller's own, the two
   * logins being compared as stored; a change made on another account keeps
   * none of its sessions. A failure is logged and does not stop the change; an
   * absent service ends no session and is logged as an error.
   */
  private void endSessionsOfAccount(HttpServletRequest request, String storedUsername) {
    try {
      SessionRevocationService sessionRevocationService = getSessionRevocationService();
      if (sessionRevocationService == null) {
        LOG.error("The session revocation service is absent: the sessions of user {} are not ended after the email change",
                  storedUsername);
        return;
      }
      boolean ownAccount = StringUtils.equals(storedUsername, getStoredUsername(getCurrentUser()));
      sessionRevocationService.revokeSessions(storedUsername, ownAccount ? getSessionId(request) : null);
    } catch (Exception e) {
      LOG.warn("The sessions of user {} could not be ended after the email change", storedUsername, e);
    }
  }

  /**
   * The login of an account as the organization stores it, whatever the
   * spelling it is asked under; the login as given when no account is stored
   * under it, or when the organization cannot be read
   */
  private String getStoredUsername(String username) {
    try {
      User user = organizationService.getUserHandler().findUserByName(username, UserStatus.ANY);
      return user == null ? username : user.getUserName();
    } catch (Exception e) {
      LOG.warn("The login of user {} as stored could not be read", username, e);
      return username;
    }
  }

  /**
   * The service is implemented in the web security module and registered in
   * the container at runtime by the Kernel-Spring bridge: it is resolved by
   * type at call time
   */
  private SessionRevocationService getSessionRevocationService() {
    return ExoContainerContext.getService(SessionRevocationService.class);
  }

  /**
   * The id of the HTTP session of the request, which is not opened when it
   * does not exist: null when the request is null or has no session
   */
  private String getSessionId(HttpServletRequest request) {
    HttpSession session = request == null ? null : request.getSession(false);
    return session == null ? null : session.getId();
  }

  /**
   * The plugin the OTP service validates the email change method with: the
   * first one of that name, as the service resolves it
   */
  private EmailChangeOtpPlugin getEmailChangeOtpPlugin() {
    List<OtpPlugin> otpPlugins = otpService.getOtpPlugins();
    OtpPlugin otpPlugin = otpPlugins == null ? null
                                             : otpPlugins.stream()
                                                         .filter(p -> EmailChangeOtpPlugin.NAME.equals(p.getName()))
                                                         .findFirst()
                                                         .orElse(null);
    return otpPlugin instanceof EmailChangeOtpPlugin emailChangeOtpPlugin ? emailChangeOtpPlugin : null;
  }

  /**
   * Sends the onboarding email to one user of the bulk action, after reading
   * the account again: enabled, and never signed in by the social profile's
   * last login time, the source of the row's Onboard action and of the users
   * list's connection filter. External users are onboarded like the others.
   * The check and the send are two reads apart: a sign-in between them still
   * receives the email. A failure on one user is logged and leaves that user
   * out, so the users already emailed stay listed and the rest are tried
   */
  private void onboardUser(String username, List<String> updatedUsers, String url) {
    try {
      UserHandler userHandler = organizationService.getUserHandler();
      User user = userHandler.findUserByName(username);
      if (user == null) {
        LOG.warn("Cannot find user by username {} for onboarding, he is disabled or not existing", username);
        return;
      }
      Identity identity = identityManager.getOrCreateUserIdentity(username);
      if (identity.getProfile().getProperty(Profile.LAST_LOGIN_TIME) != null) {
        LOG.warn("User {} is already logged in, he cannot be enrolled", username);
      } else if (sendOnBoardingEmail((UserImpl) user, new StringBuilder(url), null)) {
        updatedUsers.add(username);
      }
    } catch (Exception e) {
      LOG.warn("The onboarding email of {} could not be sent, the user is left out of the updated users", username, e);
    }
  }

  private void enableUser(String username, List<String> updatedUsers) {
    try {
      UserHandler userHandler = organizationService.getUserHandler();
      User user = userHandler.findUserByName(username, UserStatus.DISABLED);
      if (user == null) {
        LOG.warn("Username {} is not found in disabled user list. He does not exists, or he is already enabled", username);
      } else {
        organizationService.getUserHandler().setEnabled(username, true, true);
        addWhenStatusHolds(username, true, updatedUsers);
      }
    } catch (Exception e) {
      LOG.warn("The account {} could not be enabled, the user is left out of the updated users", username, e);
    }
  }

  private void disableUser(String username, List<String> updatedUsers, String currentUsername) {
    try {
      UserHandler userHandler = organizationService.getUserHandler();
      User user = userHandler.findUserByName(username, UserStatus.ENABLED);
      if (user == null) {
        LOG.warn("Username {} is not found in enabled user list. He does not exists, or he is already disabled", username);
      } else if (StringUtils.equals(currentUsername, user.getUserName())) {
        LOG.warn("User {} tries to suspend his own account. Not allowed", currentUsername);
      } else if (StringUtils.equals(userACL.getSuperUser(), user.getUserName())) {
        LOG.warn("Try to suspend superuser account {}. Not allowed", username);
      } else {
        organizationService.getUserHandler().setEnabled(username, false, true);
        addWhenStatusHolds(username, false, updatedUsers);
      }
    } catch (Exception e) {
      LOG.warn("The account {} could not be deactivated, the user is left out of the updated users", username, e);
    }
  }

  /**
   * Lists a user as updated only once the status reads back as requested, in
   * a new transaction: the store swallows a failed write, and writes nothing
   * when the deactivation option of the identity store is off
   */
  private void addWhenStatusHolds(String username, boolean enabled, List<String> updatedUsers) throws Exception {
    RequestLifeCycle.restartTransaction();
    UserHandler userHandler = organizationService.getUserHandler();
    if (userHandler instanceof CacheableUserHandlerImpl cachedUsers) {
      cachedUsers.clearCache(username);
    }
    User stored = userHandler.findUserByName(username, UserStatus.ANY);
    if (stored != null && stored.isEnabled() == enabled) {
      updatedUsers.add(username);
    } else {
      LOG.error("User {} reads back {} after being {}: left out of the updated users",
                username,
                stored == null ? "missing" : (stored.isEnabled() ? "enabled" : "deactivated"),
                enabled ? "enabled" : "deactivated");
    }
  }

  /**
   * The locale an email to the user is written in: the preferred language
   * stored on the user's profile when it names a supported locale, the
   * platform's default one otherwise
   */
  private Locale getUserLocale(String username) {
    try {
      UserProfile profile = organizationService.getUserProfileHandler().findUserProfileByName(username);
      String language = profile == null ? null : profile.getAttribute(Constants.USER_LANGUAGE);
      if (StringUtils.isNotBlank(language)) {
        LocaleConfig localeConfig = localeConfigService.getLocaleConfig(language);
        if (localeConfig != null && localeConfig.getLocale() != null) {
          return localeConfig.getLocale();
        }
      }
    } catch (Exception e) {
      LOG.debug("The preferred language of {} could not be read, the default one is used", username, e);
    }
    return localeConfigService.getDefaultLocaleConfig().getLocale();
  }

  private String getUrl(HttpServletRequest request) {
    StringBuilder url = new StringBuilder();
    if (request != null) {
      PortalContainer container = PortalContainer.getCurrentInstance(request.getServletContext());
      url.append(RestUtils.getConfiguredDomain()).append(container.getPortalContext().getContextPath());
    }
    return url.toString();
  }

  private Response getFormFieldRefusal(ProfileFormFieldException exception) {
    return Response.status(Status.BAD_REQUEST)
                   .type(MediaType.APPLICATION_JSON)
                   .entity(new ProfileFormFieldErrorEntity(exception.getMessage(), exception.getPropertyName()))
                   .build();
  }

}
