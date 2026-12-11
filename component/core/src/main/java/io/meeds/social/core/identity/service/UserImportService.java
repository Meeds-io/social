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
package io.meeds.social.core.identity.service;

import static io.meeds.social.core.identity.model.UserImportResult.getFieldName;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import io.meeds.core.organization.util.UserModificationSource;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.portal.rest.UserFieldValidator;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.organization.Group;
import org.exoplatform.services.organization.MembershipType;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.Query;
import org.exoplatform.services.organization.User;
import org.exoplatform.services.organization.UserHandler;
import org.exoplatform.services.organization.UserStatus;
import org.exoplatform.services.organization.idm.UserImpl;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.model.Profile.UpdateType;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.model.Attachment;
import org.exoplatform.social.core.model.AvatarAttachment;
import org.exoplatform.social.core.model.BannerAttachment;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.storage.IdentityStorageException;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;
import org.exoplatform.web.login.recovery.PasswordRecoveryService;
import org.exoplatform.web.security.security.CookieTokenService;
import org.exoplatform.portal.config.UserACL;

import io.meeds.common.ContainerTransactional;
import io.meeds.portal.security.service.SessionRevocationService;
import io.meeds.social.core.identity.model.UserImportResult;
import io.meeds.social.util.JsonUtils;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.Setter;
import lombok.SneakyThrows;

@Service
public class UserImportService {

  private static final String                   ONBOARD_USER_FIELD                = "onboardUser";

  private static final String                   EXTERNALS_GROUP                   = "/platform/externals";

  private static final String                   GUEST                             = "Guest";

  private static final List<String>             SYSTEM_PARENT_MULTIVALUED_FIELDS  = Arrays.asList("user",
                                                                                                  "phones",
                                                                                                  "ims",
                                                                                                  "urls",
                                                                                                  "manager");

  private static final String                   TYPE_FIELD                        = "type";

  private static final String                   ENABLED_FIELD                     = "enabled";

  private static final String                   TIME_ZONE_FIELD                   = "timeZone";

  private static final String                   ABOUT_ME_FIELD                    = "aboutMe";

  private static final String                   GROUPS_FIELD                      = "groups";

  private static final Log                      LOG                               = ExoLogger.getLogger(UserImportService.class);

  private static final String                   PASSWORD_FIELD                    = "password";

  private static final String                   FIRST_NAME_FIELD                  = "firstName";

  private static final String                   LAST_NAME_FIELD                   = "lastName";

  private static final String                   EMAIL_FIELD                       = "email";

  private static final String                   USER_NAME_FIELD                   = "userName";

  private static final String                   CREATION_SOURCE_CSV               = "fileImportation";

  /**
   * The error of a line whose email is held by another account
   */
  private static final String                   EMAIL_ALREADY_EXISTS_ERROR        = "EMAIL:ALREADY_EXISTS";

  /**
   * The error of a line that gives another email to an account synchronized
   * from a directory, whose email is changed in the directory only
   */
  private static final String                   EMAIL_EXTERNAL_STORE_ERROR        = "EMAIL:EXTERNAL_STORE";

  private static final List<String>             STANDARD_FIELDS                   = List.of(USER_NAME_FIELD,
                                                                                            PASSWORD_FIELD,
                                                                                            TYPE_FIELD,
                                                                                            GROUPS_FIELD,
                                                                                            ABOUT_ME_FIELD,
                                                                                            TIME_ZONE_FIELD,
                                                                                            ENABLED_FIELD);

  private static final List<String>             NOT_PROPERTY_FIELDS               = List.of(USER_NAME_FIELD,
                                                                                            FIRST_NAME_FIELD,
                                                                                            LAST_NAME_FIELD,
                                                                                            PASSWORD_FIELD,
                                                                                            EMAIL_FIELD,
                                                                                            GROUPS_FIELD,
                                                                                            ENABLED_FIELD,
                                                                                            TYPE_FIELD);

  private static final UserFieldValidator       USERNAME_VALIDATOR                =
                                                                   new UserFieldValidator(USER_NAME_FIELD, true, false);

  private static final UserFieldValidator       EMAIL_VALIDATOR                   =
                                                                new UserFieldValidator(EMAIL_FIELD, false, false);

  private static final UserFieldValidator       LASTNAME_VALIDATOR                =
                                                                   new UserFieldValidator(LAST_NAME_FIELD, false, true);

  private static final UserFieldValidator       FIRSTNAME_VALIDATOR               =
                                                                    new UserFieldValidator(FIRST_NAME_FIELD, false, true);

  private static final UserFieldValidator       PASSWORD_VALIDATOR                = new UserFieldValidator(PASSWORD_FIELD,
                                                                                                           false,
                                                                                                           false,
                                                                                                           8,
                                                                                                           255);

  private static final List<UserFieldValidator> USER_FIELD_VALIDATORS             = Arrays.asList(USERNAME_VALIDATOR,
                                                                                                  EMAIL_VALIDATOR,
                                                                                                  LASTNAME_VALIDATOR,
                                                                                                  FIRSTNAME_VALIDATOR,
                                                                                                  PASSWORD_VALIDATOR);

  private static final List<UserFieldValidator> USER_FIELD_NO_PASSWORD_VALIDATORS = Arrays.asList(USERNAME_VALIDATOR,
                                                                                                  EMAIL_VALIDATOR,
                                                                                                  LASTNAME_VALIDATOR,
                                                                                                  FIRSTNAME_VALIDATOR);

  protected Map<String, UserImportResult>       importUsersProcessing             = new ConcurrentHashMap<>();

  protected ExecutorService                     importExecutorService             = null;

  @Autowired
  @Setter
  private IdentityManager                       identityManager;

  @Autowired
  @Setter
  private OrganizationService                   organizationService;

  @Autowired
  @Setter
  private ProfilePropertyService                profilePropertyService;

  @Autowired
  @Setter
  private LocaleConfigService                   localeConfigService;

  @Autowired
  @Setter
  private PasswordRecoveryService               passwordRecoveryService;

  @Autowired
  @Setter
  private UploadService                         uploadService;

  @Autowired
  private UserACL                               userAcl;

  @Autowired
  @Setter
  private AccountKindService                    accountKindService;

  // the token service of the remember-me tokens, not one of the services
  // extending it: the three share one store, told apart by the token type
  @Autowired
  @Qualifier("org.exoplatform.web.security.security.CookieTokenService")
  private CookieTokenService                    cookieTokenService;

  @Autowired
  private SessionRevocationService              sessionRevocationService;

  private Group                                 externalsGroup                    = null;

  private MembershipType                        memberMembershipType              = null;

  @PostConstruct
  public void init() {
    this.importExecutorService = Executors.newSingleThreadExecutor();
  }

  @PreDestroy
  public void stop() {
    this.importExecutorService.shutdownNow();
  }

  public UserImportResult getUsersImportResult(String uploadId) {
    return importUsersProcessing.get(uploadId);
  }

  public void cleanUsersImportResult(String uploadId) {
    importUsersProcessing.remove(uploadId);
    uploadService.removeUploadResource(uploadId);
  }

  /**
   * Imports the accounts of an uploaded CSV file, keeping no session of the
   * accounts whose email changes: same as
   * {@link #importUsers(String, String, Locale, String, boolean, String)} with
   * no session to keep.
   *
   * @param uploadId the id of the uploaded file
   * @param modifierUsername the login of the user who requested the import
   * @param locale the locale of the request
   * @param url the base URL of the onboarding emails
   * @param sync true to import within the call, false to import in the
   *          background
   */
  public void importUsers(String uploadId,
                          String modifierUsername,
                          Locale locale,
                          String url,
                          boolean sync) {
    importUsers(uploadId, modifierUsername, locale, url, sync, null);
  }

  /**
   * Imports the accounts of an uploaded CSV file. A line that gives an
   * existing account another email ends the sessions of that account, but the
   * kept one when the account is the modifier's own, the two logins being
   * compared as stored: the browser that requested the import goes on, as it
   * does when a user changes their own email from the other screens. The
   * sessions of any other account all end. The session id is read when the
   * import is requested and used as is, also when the import runs in the
   * background after that session has ended: an id that names no session keeps
   * none.
   *
   * @param uploadId the id of the uploaded file
   * @param modifierUsername the login of the user who requested the import
   * @param locale the locale of the request
   * @param url the base URL of the onboarding emails
   * @param sync true to import within the call, false to import in the
   *          background
   * @param keptSessionId the HTTP session id of the browser that requested the
   *          import; null or blank to keep no session
   */
  public void importUsers(String uploadId,
                          String modifierUsername,
                          Locale locale,
                          String url,
                          boolean sync,
                          String keptSessionId) {
    UploadResource uploadResource = uploadService.getUploadResource(uploadId);
    if (uploadResource == null) {
      throw new IllegalArgumentException("UPLOAD_ID:NOT_FOUND");
    }

    UserImportResult userImportResult = new UserImportResult();
    importUsersProcessing.put(uploadId, userImportResult);

    // count file lines
    try (BufferedReader reader = new BufferedReader(new FileReader(uploadResource.getStoreLocation()))) {
      userImportResult.setCount(reader.lines().count() - 1);
    } catch (FileNotFoundException e) {
      throw new IllegalStateException("UPLOAD_ID_FILE:NOT_FOUND");
    } catch (IOException e) {
      throw new IllegalStateException("ERROR_READING_FILE");
    }

    if (userImportResult.getCount() < 1) {
      throw new IllegalArgumentException("BAD_FORMAT:FILE_EMPTY");
    }

    if (sync) {
      importUsers(uploadResource.getStoreLocation(), userImportResult, modifierUsername, locale, url, keptSessionId);
    } else {
      importUsersAsync(uploadResource.getStoreLocation(), userImportResult, modifierUsername, locale, url, keptSessionId);
    }
  }

  protected void importUsersAsync(String fileLocation,
                                  UserImportResult userImportResult,
                                  String modifierUsername,
                                  Locale locale,
                                  String url,
                                  String keptSessionId) {
    importExecutorService.execute(() -> importUsersTransactional(fileLocation,
                                                                 userImportResult,
                                                                 modifierUsername,
                                                                 locale,
                                                                 url,
                                                                 keptSessionId));
  }

  @ContainerTransactional
  protected void importUsersTransactional(String fileLocation,
                                          UserImportResult userImportResult,
                                          String modifierUsername,
                                          Locale locale,
                                          String url,
                                          String keptSessionId) {
    importUsers(fileLocation, userImportResult, modifierUsername, locale, url, keptSessionId);
  }

  /**
   * Imports the lines of a file, keeping no session of the accounts whose
   * email changes: same as
   * {@link #importUsers(String, UserImportResult, String, Locale, String, String)}
   * with no session to keep.
   */
  protected void importUsers(String fileLocation,
                             UserImportResult userImportResult,
                             String modifierUsername,
                             Locale locale,
                             String url) {
    importUsers(fileLocation, userImportResult, modifierUsername, locale, url, null);
  }

  /**
   * Imports the lines of a file. The login of the modifier is read once, as
   * the organization stores it (the login as given when it cannot be read),
   * and a line that changes the email of the account stored under that login
   * keeps the given session, as
   * {@link #importUsers(String, String, Locale, String, boolean, String)}
   * states; every other line that changes an email keeps none.
   */
  @SneakyThrows
  protected void importUsers(String fileLocation,
                             UserImportResult userImportResult,
                             String modifierUsername,
                             Locale locale,
                             String url,
                             String keptSessionId) {
    try (BufferedReader reader = new BufferedReader(new FileReader(fileLocation))) {
      // Retrieve header line and import others
      String headerLine = null;
      headerLine = reader.readLine();
      if (StringUtils.isBlank(headerLine)) {
        return;
      }
      List<String> fields = new ArrayList<>(Arrays.stream(headerLine.split(",")).map(String::trim).toList());
      List<String> unauthorizedFields = computeFields(userImportResult, fields);
      String sessionToKeep = StringUtils.isBlank(keptSessionId) ? null : keptSessionId;
      String modifierStoredUsername = sessionToKeep == null ? null : getStoredUsername(modifierUsername);

      String userCSVLine = reader.readLine();
      while (userCSVLine != null) {
        userImportResult.incrementProcessed();
        if (StringUtils.isNotBlank(userCSVLine)) {
          try { // NOSONAR
            importUser(userImportResult,
                       modifierUsername,
                       modifierStoredUsername,
                       sessionToKeep,
                       locale,
                       url,
                       fields,
                       unauthorizedFields,
                       userCSVLine);
          } catch (Throwable e) { // NOSONAR
            LOG.warn("Error importing user data at line '{}'. Continue processing other lines",
                     userImportResult.getProcessedCount() + 1,
                     e);
          } finally {
            RequestLifeCycle.restartTransaction();
          }
        }
        userCSVLine = reader.readLine();
      }
    }
  }

  protected String importUser(UserImportResult userImportResult, // NOSONAR
                              String modifierUsername,
                              String modifierStoredUsername,
                              String keptSessionId,
                              Locale locale,
                              String url,
                              List<String> fields,
                              List<String> fieldsToRemove,
                              String userCSVLine) throws Exception {
    List<String> userProperties = Arrays.asList(userCSVLine.split(","));
    JSONObject userObject = new JSONObject();
    for (int i = 0; i < fields.size(); i++) {
      if (i < userProperties.size()) {
        userObject.put(fields.get(i), userProperties.get(i));
      }
    }
    UserImpl user = JsonUtils.fromJsonString(userObject.toString(), UserImpl.class);
    String userName = user.getUserName();
    if (StringUtils.isBlank(userName)) {
      userImportResult.addErrorMessage(userName, "BAD_LINE_FORMAT:MISSING_USERNAME");
      return userName;
    } else if (userProperties.size() < fields.size()) {
      userImportResult.addErrorMessage(userName, "BAD_LINE_FORMAT");
      return userName;
    }

    UserHandler userHandler = organizationService.getUserHandler();
    User existingUser = userHandler.findUserByName(userName, UserStatus.ANY);
    String errorMessage = null;
    try {
      errorMessage = validateUser(userObject, locale, fields, existingUser);
    } catch (Exception e) {
      errorMessage = "USER_VALIDATION_ERROR:" + e.getMessage();
    }
    if (StringUtils.isNotBlank(errorMessage)) {
      userImportResult.addErrorMessage(userName, errorMessage);
      return userName;
    }
    boolean emailChanged = existingUser != null && !StringUtils.equals(existingUser.getEmail(), user.getEmail());
    if (emailChanged) {
      if (!existingUser.isInternalStore()) {
        if (!StringUtils.equalsIgnoreCase(existingUser.getEmail(), user.getEmail())) {
          // The directory's email would overwrite this one at the next
          // synchronization: nothing of the line is written. A change of
          // letter case alone names the same address and is imported.
          userImportResult.addErrorMessage(userName, EMAIL_EXTERNAL_STORE_ERROR);
          return userName;
        }
      } else if (isEmailAlreadyExists(existingUser.getUserName(), user.getEmail())) {
        // The email of another account, the stored login being the one of the
        // account itself whatever its spelling in the line: nothing of the
        // line is written
        userImportResult.addErrorMessage(userName, EMAIL_ALREADY_EXISTS_ERROR);
        return userName;
      }
    }
    boolean onboardUser = userObject.has(ONBOARD_USER_FIELD) && userObject.getString(ONBOARD_USER_FIELD).equals("true");
    boolean userStatus = userObject.has(ENABLED_FIELD) && ("true".equalsIgnoreCase(userObject.getString(ENABLED_FIELD))
                                                           || "false".equalsIgnoreCase(userObject.getString(ENABLED_FIELD)));

    UserModificationSource.setSource("fileImportation");
    try {
      if (existingUser != null) {
        if (LOG.isDebugEnabled()) {
          LOG.debug("Skipping password update for: {}", userName);
        }
        // skipping password overwrite from csvLine
        user.setPassword(null);
        try {
          user.setEnabled(true);
          userHandler.saveUser(user, true);
          if (userStatus) {
            boolean enabled = Boolean.parseBoolean(userObject.getString(ENABLED_FIELD));
            userHandler.setEnabled(userName, enabled, true);
            user.setEnabled(enabled);
          }
        } catch (Exception e) {
          LOG.warn("Error updating user {}", userName, e);
          userImportResult.addErrorMessage(userName, "UPDATE_USER_ERROR:" + e.getMessage());
          return userName;
        } finally {
          try {
            RequestLifeCycle.restartTransaction();
          } finally {
            if (emailChanged) {
              // Whether or not the store reports the write as done, and
              // whether or not the commit succeeds: the store commits around
              // its listeners, so a failure they raise may follow a stored
              // email
              endLinksOfFormerEmail(existingUser.getUserName());
              endSessionsOfFormerEmail(existingUser.getUserName(), modifierStoredUsername, keptSessionId);
            }
          }
        }
        onboardUser = onboardUser
          && existingUser.isEnabled()
          && (existingUser.getLastLoginTime().getTime() == existingUser.getCreatedDate().getTime());
      } else if (isEmailAlreadyExists(user.getUserName(), user.getEmail())) {
        userImportResult.addErrorMessage(userName, EMAIL_ALREADY_EXISTS_ERROR);
        return userName;
      } else {
        try {
          user.setCreationSource(CREATION_SOURCE_CSV);
          userHandler.createUser(user, true);
          if (userStatus) {
            boolean enabled = Boolean.parseBoolean(userObject.getString(ENABLED_FIELD));
            userHandler.setEnabled(userName, enabled, true);
            user.setEnabled(enabled);
          }
        } catch (Exception e) {
          LOG.warn("Error importing user {}", userName, e);
          userImportResult.addErrorMessage(userName, "CREATE_USER_ERROR:" + e.getMessage());
          return userName;
        } finally {
          RequestLifeCycle.restartTransaction();
        }
      }
    } finally {
      UserModificationSource.clear();
    }

    updateUserProfileProperties(userImportResult, modifierUsername, fieldsToRemove, userObject, userName);

    addUserMemberships(user, userObject, userImportResult);

    // onboard user if the onboardUser csv field is true, the user is enabled
    // and not yet logged in
    if (onboardUser) {
      sendOnBoardingEmail(user, modifierUsername, url);
    }
    return userName;
  }

  protected void updateUserProfileProperties(UserImportResult userImportResult,
                                             String modifierUsername,
                                             List<String> fieldsToRemove,
                                             JSONObject userObject,
                                             String userName) {
    try {
      Map<String, Object> userProfileProperties = computeUserProfileProperties(fieldsToRemove, userObject);
      saveProfile(userName, userProfileProperties, modifierUsername);
    } catch (ObjectNotFoundException e) {
      LOG.info("User Identity profile {} wasn't found, ignore processing profile properties. This may happen when user is disabled",
               userName);
    } catch (IdentityStorageException e) {
      LOG.warn("Error saving user profile {}", userName, e);
      userImportResult.addWarnMessage(userName, e.getMessageKey());
    } catch (Exception e) {
      LOG.warn("Error saving user profile {}", userName, e);
      userImportResult.addWarnMessage(userName, "CREATE_USER_PROFILE_ERROR:" + e.getMessage());
    }
  }

  protected Map<String, Object> computeUserProfileProperties(List<String> fieldsToRemove, JSONObject userObject) {
    // Delete imported User object properties
    // And properties to ignore
    JSONObject userObjectCopy = new JSONObject();
    Iterator<String> keys = userObject.keys();
    while (keys.hasNext()) {
      String k = keys.next();
      if (!fieldsToRemove.contains(k) && !NOT_PROPERTY_FIELDS.contains(k)) {
        userObjectCopy.put(k, userObject.getString(k));
      }
    }

    Map<String, Object> userProfileProperties = new HashMap<>();
    Iterator<String> properties = userObjectCopy.keys();
    while (properties.hasNext()) {
      String propertyName = properties.next();
      String propertyValue = userObjectCopy.getString(propertyName);
      ProfilePropertySetting propertySetting;
      ProfilePropertySetting parentPropertySetting = null;
      propertySetting = profilePropertyService.getProfileSettingByName(propertyName);
      if (propertySetting == null && propertyName.contains(".")) {
        String[] propertyNames = propertyName.split("\\.");
        propertySetting = profilePropertyService.getProfileSettingByName(propertyNames[1]);
      }
      if (propertySetting != null && propertySetting.getParentId() != null) {
        parentPropertySetting = profilePropertyService.getProfileSettingById(propertySetting.getParentId());
      }
      Map<String, String> childPropertyMap = new HashMap<>();
      childPropertyMap.put("value", propertyValue);
      if (propertySetting != null && propertySetting.isMultiValued()) {
        userProfileProperties.computeIfAbsent(propertySetting.getPropertyName(), k -> new ArrayList<Map<String, String>>());
        @SuppressWarnings("unchecked")
        ArrayList<Map<String, String>> values =
                                              (ArrayList<Map<String, String>>) userProfileProperties.get(propertySetting.getPropertyName());
        for (String val : propertyValue.split(";")) {
          Map<String, String> childProperty = new HashMap<>();
          childProperty.put("value", val);
          values.add(childProperty);
        }
        userProfileProperties.put(propertySetting.getPropertyName(), values);
      } else if (parentPropertySetting != null) {
        childPropertyMap.put("key", propertySetting.getPropertyName());
        userProfileProperties.computeIfAbsent(parentPropertySetting.getPropertyName(), k -> new ArrayList<Map<String, String>>());
        @SuppressWarnings("unchecked")
        ArrayList<Map<String, String>> values =
                                              (ArrayList<Map<String, String>>) userProfileProperties.get(parentPropertySetting.getPropertyName());
        values.add(childPropertyMap);
        userProfileProperties.put(parentPropertySetting.getPropertyName(), values);
      } else {
        userProfileProperties.put(propertyName, propertyValue);
      }
    }
    return userProfileProperties;
  }

  @SneakyThrows
  protected void addUserMemberships(UserImpl user, // NOSONAR
                                    JSONObject userObject,
                                    UserImportResult userImportResult) {
    try {
      if (userObject.has(TYPE_FIELD)
          && GUEST.equalsIgnoreCase(userObject.getString(TYPE_FIELD))) {
        RequestLifeCycle.restartTransaction();
        try {
          linkMembership(user,
                         getExternalsGroup(),
                         getMemberMembershipType(),
                         userImportResult);
          organizationService.getMembershipHandler()
                             .removeMembership(String.format("member:%s:/platform/users",
                                                             user.getUserName()),
                                               true);
        } finally {
          RequestLifeCycle.restartTransaction();
        }
      }
      String memberships = userObject.has(GROUPS_FIELD) ? userObject.getString(GROUPS_FIELD) : null;
      if (StringUtils.isNotBlank(memberships)) {
        String[] membershipsList = memberships.split(";");
        for (String membershipExpression : membershipsList) {
          String membershipType = membershipExpression.contains(":") ?
                                                                     StringUtils.trim(membershipExpression.split(":")[0]) :
                                                                     SpaceUtils.MEMBER;
          String groupId = membershipExpression.contains(":") ? StringUtils.trim(membershipExpression.split(":")[1]) :
                                                              membershipExpression;
          Group groupObject = organizationService.getGroupHandler().findGroupById(groupId);
          if (groupObject == null) {
            userImportResult.addWarnMessage(user.getUserName(), "GROUP_NOT_EXISTS:" + groupId);
          } else {
            MembershipType mType = organizationService.getMembershipTypeHandler()
                                                      .findMembershipType(membershipType);
            if (mType == null) {
              userImportResult.addWarnMessage(user.getUserName(), "MEMBERSHIP_TYPE_NOT_EXISTS:" + membershipType);
            } else {
              linkMembership(user, groupObject, mType, userImportResult);
            }
          }
        }
      }
    } catch (Exception e) {
      userImportResult.addWarnMessage(user.getUserName(), "IMPORT_MEMBERSHIP_ERROR:" + e.getMessage());
    }
  }

  protected void linkMembership(UserImpl user, Group groupObject, MembershipType mType, UserImportResult userImportResult) {
    try {
      organizationService.getMembershipHandler().linkMembership(user, groupObject, mType, true);
    } catch (Exception e) {
      userImportResult.addWarnMessage(user.getUserName(), "IMPORT_MEMBERSHIP_ERROR:" + e.getMessage());
    }
  }

  protected List<String> computeFields(UserImportResult userImportResult, List<String> fields) { // NOSONAR
    List<String> unauthorizedFields = new ArrayList<>();
    for (String field : fields) {
      if (!STANDARD_FIELDS.contains(field)) {
        if (!field.contains(".")) {
          ProfilePropertySetting propertySetting = profilePropertyService.getProfileSettingByName(field);
          if (propertySetting != null && !propertySetting.getPropertyName().equals(field)) {
            propertySetting = null;
          }
          if (propertySetting == null) {
            userImportResult.addWarnMessage("ALL", "PROFILE_PROPERTY_DOES_NOT_EXIST:" + field);
            unauthorizedFields.add(field);
          } else if (propertySetting.isHasChildProperties()) {
            userImportResult.addWarnMessage("ALL", "PARENT_PROPERTY_SHOULD_NOT_HAVE_VALUES:" + field);
            unauthorizedFields.add(field);
          } else if (propertySetting.isMultiValued() && !SYSTEM_PARENT_MULTIVALUED_FIELDS.contains(field)) {
            userImportResult.addWarnMessage("ALL", "CUSTOM_FIELD_MULTIVALUED:" + field);
            unauthorizedFields.add(field);
          }
        } else {
          String[] fieldNames = field.split("\\.");
          ProfilePropertySetting parentProperty = profilePropertyService.getProfileSettingByName(fieldNames[0]);
          if (parentProperty != null && !parentProperty.getPropertyName().equals(fieldNames[0])) {
            parentProperty = null;
          }
          if (fieldNames.length > 2) {
            userImportResult.addWarnMessage("ALL", "PROPERTY_HAS_MORE_THAN_ONE_PARENT:" + field);
            unauthorizedFields.add(field);
          } else if (parentProperty == null) {
            userImportResult.addWarnMessage("ALL", "PROPERTY_HAS_MISSING_PARENT_PROPERTY:" + field);
            unauthorizedFields.add(field);
          } else if (parentProperty.isMultiValued()
                     && !SYSTEM_PARENT_MULTIVALUED_FIELDS.contains(parentProperty.getPropertyName())) {
            userImportResult.addWarnMessage("ALL", "CUSTOM_PARENT_FIELD:" + field);
            unauthorizedFields.add(field);
          }
        }
      }
    }
    return unauthorizedFields;
  }

  protected void saveProfile(String username,
                             Map<String, Object> profileProperties,
                             String modifierUsername) throws ObjectNotFoundException, IllegalAccessException, IOException {
    Identity userIdentity = identityManager.getOrCreateUserIdentity(username);
    if (userIdentity == null) {
      throw new ObjectNotFoundException("User identity of " + username + " wasn't found. It can be due to a disabled user.");
    } else {
      Profile profile = userIdentity.getProfile();

      Set<Entry<String, Object>> profileEntries = profileProperties.entrySet();
      for (Entry<String, Object> entry : profileEntries) {
        String name = entry.getKey();
        Object value = entry.getValue();
        String fieldName = getFieldName(name);
        updateProfileField(profile, fieldName, value, false, modifierUsername);
      }
      identityManager.updateProfile(profile, modifierUsername, true);
    }
  }

  /**
   * Sets one property of an imported user's profile, refusing the properties
   * an import may not write: a non-editable property to a non-administrator,
   * the external flag, the account kind and the user name to anyone, and a
   * property an account kind keeps for administrators to a non-administrator
   * on an account of that kind.
   *
   * @param profile the profile to update
   * @param name the property name
   * @param value the property value, or the upload id of an avatar or a banner
   * @param save whether to save the profile once the property is set
   * @param modifierUsername the user who runs the import
   * @throws IllegalAccessException when the property may not be written by
   *           the modifier
   * @throws IOException when an uploaded avatar or banner cannot be read
   */
  protected void updateProfileField(Profile profile,
                                    String name,
                                    Object value,
                                    boolean save,
                                    String modifierUsername) throws IllegalAccessException, IOException {
    accountKindService.checkPropertyUpdate(profile, name, modifierUsername);
    ProfilePropertySetting propertySetting = profilePropertyService.getProfileSettingByName(name);
    if (propertySetting != null && !propertySetting.isEditable() && !userAcl.getUserIdentity(modifierUsername).isMemberOf(userAcl.getAdminGroups())) {
      throw new IllegalAccessException(String.format("Not allowed to update non modifiable field '%s'", name));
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
          identityManager.updateProfile(profile, modifierUsername, true);
        }
      } finally {
        uploadService.removeUploadResource(value.toString());
      }
    } else {
      profile.setProperty(name, value);
      if (save) {
        identityManager.updateProfile(profile, modifierUsername, true);
      }
    }
  }

  protected String validateUser(JSONObject userObject, Locale locale, List<String> fields, User existingUser) {
    String errorMessage = null;
    Iterator<UserFieldValidator> iterator = fields.contains(PASSWORD_FIELD) ? USER_FIELD_VALIDATORS.iterator() :
                                                                            USER_FIELD_NO_PASSWORD_VALIDATORS.iterator();
    while (iterator.hasNext() && errorMessage == null) {
      UserFieldValidator userFieldValidator = iterator.next();
      String fieldName = userFieldValidator.getField();
      String fieldValue = userObject.has(fieldName) ? userObject.getString(fieldName) : null;
      if (!isStoredName(existingUser, fieldName, fieldValue)) {
        errorMessage = userFieldValidator.validate(locale, fieldValue);
      }
    }
    return errorMessage;
  }

  /**
   * A first or last name an existing account already holds is not checked
   * against any name rule again: an account whose name predates a rule stays
   * importable until that name is changed
   */
  private boolean isStoredName(User existingUser, String fieldName, String fieldValue) {
    if (existingUser == null) {
      return false;
    } else if (FIRST_NAME_FIELD.equals(fieldName)) {
      return StringUtils.equals(existingUser.getFirstName(), fieldValue);
    } else if (LAST_NAME_FIELD.equals(fieldName)) {
      return StringUtils.equals(existingUser.getLastName(), fieldValue);
    } else {
      return false;
    }
  }

  protected void sendOnBoardingEmail(UserImpl user, String modifierUsername, String url) throws IllegalAccessException,
                                                                                         IOException {
    Locale locale = localeConfigService.getDefaultLocaleConfig().getLocale();
    boolean onBoardingEmailSent = passwordRecoveryService.sendOnboardingEmail(user, locale, new StringBuilder(url));
    if (onBoardingEmailSent) {
      Identity userIdentity = identityManager.getOrCreateUserIdentity(user.getUserName());
      Profile profile = userIdentity.getProfile();
      updateProfileField(profile,
                         Profile.ENROLLMENT_DATE,
                         String.valueOf(Calendar.getInstance().getTimeInMillis()),
                         true,
                         modifierUsername);
    }
  }

  /**
   * Deletes the password reset links and the onboarding links of the account,
   * and its remember-me tokens, as the account's own email change does: each
   * deletion that fails is logged and does not stop the others nor the import.
   * The login is the stored one, under which the tokens are kept, whatever
   * its spelling in the line.
   */
  private void endLinksOfFormerEmail(String username) {
    deleteTokens(username, CookieTokenService.FORGOT_PASSWORD_TOKEN, "password reset links");
    deleteTokens(username, CookieTokenService.ONBOARD_TOKEN, "onboarding links");
    deleteTokens(username, CookieTokenService.REMEMBER_ME_TOKEN, "remember-me tokens");
  }

  /**
   * Ends the sessions of the account, as the account's own email change ends
   * the other ones: the sessions opened with the former email stop being
   * served. The kept session goes on only when the account is the modifier's
   * own, the two logins being compared as stored; no session of any other
   * account goes on. A failure is logged and does not stop the import. The
   * login is the stored one, under which the sessions are kept.
   *
   * @param username the login of the account, as stored
   * @param modifierStoredUsername the login of the modifier, as stored
   * @param keptSessionId the session of the browser that requested the import,
   *          null when none is kept
   */
  private void endSessionsOfFormerEmail(String username, String modifierStoredUsername, String keptSessionId) {
    try {
      boolean ownAccount = StringUtils.equals(username, modifierStoredUsername);
      sessionRevocationService.revokeSessions(username, ownAccount ? keptSessionId : null);
    } catch (Exception e) {
      LOG.warn("The sessions of user {} could not be ended after the email change", username, e);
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

  private void deleteTokens(String username, String tokenType, String description) {
    try {
      cookieTokenService.deleteTokensByUsernameAndType(username, tokenType);
    } catch (Exception e) {
      LOG.warn("The {} of user {} could not be deleted after the email change", description, username, e);
    }
  }

  protected boolean isEmailAlreadyExists(String username, String email) throws Exception {
    Query query = new Query();
    query.setEmail(email);
    ListAccess<User> users = organizationService.getUserHandler().findUsersByQuery(query, UserStatus.ANY);
    int usersLength = users.getSize();
    return usersLength > 1 || (usersLength == 1 && !StringUtils.equals(users.load(0, 1)[0].getUserName(), username));
  }

  private Group getExternalsGroup() throws Exception {
    if (externalsGroup == null) {
      externalsGroup = organizationService.getGroupHandler().findGroupById(EXTERNALS_GROUP);
    }
    return externalsGroup;
  }

  private MembershipType getMemberMembershipType() throws Exception {
    if (memberMembershipType == null) {
      memberMembershipType = organizationService.getMembershipTypeHandler().findMembershipType("member");
    }
    return memberMembershipType;
  }

}
