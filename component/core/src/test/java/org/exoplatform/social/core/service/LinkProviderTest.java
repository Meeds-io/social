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
package org.exoplatform.social.core.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.springframework.beans.BeanUtils;

import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.commons.api.settings.data.Context;
import org.exoplatform.commons.api.settings.data.Scope;
import org.exoplatform.services.cache.ExoCache;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;
import org.exoplatform.social.core.storage.cache.SocialStorageCacheService;
import org.exoplatform.social.core.storage.cache.model.data.ActivityData;
import org.exoplatform.social.core.storage.cache.model.key.ActivityKey;
import org.exoplatform.social.core.test.AbstractCoreTest;

import io.meeds.social.core.identity.plugin.TestAccountKindPlugin;
import io.meeds.social.usercard.service.UserCardSettingService;

public class LinkProviderTest extends AbstractCoreTest { // NOSONAR

  private static final Scope USER_CARD_SCOPE = new Scope(Scope.GLOBAL.getName(), "UserCardSettings");

  public void testGetProfileLink() {
    final String portalOwner = "classic";

    Identity rootIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "root");
    assertNotNull(rootIdentity);
    assertNotNull(rootIdentity.getProfile());
    String rootFullName = rootIdentity.getProfile().getFullName();
    assertNotNull("rootFullName must not be null.", rootFullName);

    // but when we have the identity we generate a link
    String actualLink = LinkProvider.getProfileLink(rootIdentity.getRemoteId(), portalOwner);
    Object external = rootIdentity.getProfile().getProperty(Profile.EXTERNAL);
    String expected = "<a class=\"user-suggester\" href=\"http://localhost:8080/portal/" + portalOwner
        + "/profile/" +
        rootIdentity.getRemoteId() + "\" "
        + "target=\"_parent\" v-identity-popover=\"{id: '" + rootIdentity.getId() + "',username: '" + rootIdentity.getRemoteId()
        + "',fullName: '"
        + rootIdentity.getProfile().getFullName() + "',avatar: '" + rootIdentity.getProfile().getAvatarUrl().replace("&", "&amp;") + "',position: '"
        + StringUtils.trimToEmpty(rootIdentity.getProfile().getPosition()) + "',external: '"
        + (external == null ? "false" : external)
        + "',enabled: '" + (rootIdentity.isEnable() && !rootIdentity.isDeleted())
        + "',deleted: '" + rootIdentity.isDeleted()
        + "',displayedEmail: '" + Objects.toString(rootIdentity.getProfile().getProperty(Profile.DISPLAYED_EMAIL), "")
        + "',displayedPhone: '" + Objects.toString(rootIdentity.getProfile().getProperty(Profile.DISPLAYED_PHONE), "")
        + "',}\">" + rootFullName + "</a>";
    assertEquals(expected, actualLink);
  }

  public void testGetProfileLinkEscapesEveryPopoverValue() {
    Identity johnIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    Profile profile = johnIdentity.getProfile();
    profile.setProperty(Profile.DISPLAYED_EMAIL, "o'hara\"@example.com");
    profile.setProperty(Profile.DISPLAYED_PHONE, "+33 $1 \\ 42");
    identityManager.updateProfile(profile);
    try {
      String link = LinkProvider.getProfileLink("john", "classic");

      assertTrue(link, link.contains("displayedEmail: 'o\\'hara&quot;@example.com'"));
      assertTrue(link, link.contains("displayedPhone: '+33 $1 \\\\ 42'"));
    } finally {
      profile.setProperty(Profile.DISPLAYED_EMAIL, null);
      profile.setProperty(Profile.DISPLAYED_PHONE, null);
      identityManager.updateProfile(profile);
    }
  }

  public void testGetProfileLinkKeepsMarkupSequencesOutOfThePopoverAttribute() {
    // the sequences for which an HTML sanitizer drops an attribute
    Pattern markup = Pattern.compile("((--!?|])>)|</(style|script|title|xmp|textarea|noscript|iframe|noembed|noframes)",
                                     Pattern.CASE_INSENSITIVE);
    Identity johnIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    Profile profile = johnIdentity.getProfile();
    profile.setProperty(Profile.POSITION, "Lead --> ops");
    profile.setProperty(Profile.DISPLAYED_EMAIL, "a]>b@example.com");
    profile.setProperty(Profile.DISPLAYED_PHONE, "</script 42");
    identityManager.updateProfile(profile);
    try {
      String link = LinkProvider.getProfileLink("john", "classic");

      Matcher attribute = Pattern.compile("v-identity-popover=\"([^\"]*)\"").matcher(link);
      assertTrue(link, attribute.find());
      String literal = StringEscapeUtils.unescapeHtml4(attribute.group(1));
      assertFalse(literal, markup.matcher(literal).find());
      assertEquals("Lead --> ops", popoverValue(literal, "position"));
      assertEquals("a]>b@example.com", popoverValue(literal, "displayedEmail"));
      assertEquals("</script 42", popoverValue(literal, "displayedPhone"));
    } finally {
      profile.setProperty(Profile.POSITION, null);
      profile.setProperty(Profile.DISPLAYED_EMAIL, null);
      profile.setProperty(Profile.DISPLAYED_PHONE, null);
      identityManager.updateProfile(profile);
    }
  }

  /**
   * The link is the same text for every reader: it carries the position, the
   * e-mail address and the phone of its owner while the owner shows them, and
   * none of those they hid, whoever reads it
   */
  public void testGetProfileLinkCarriesNoHiddenProperty() throws Exception {
    ProfilePropertyService profilePropertyService = getContainer().getComponentInstanceOfType(ProfilePropertyService.class);
    Identity johnIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    long johnId = Long.parseLong(johnIdentity.getId());
    List<ProfilePropertySetting> createdSettings = new ArrayList<>();
    List<Long> settingIds = new ArrayList<>();
    for (String name : List.of(Profile.POSITION, Profile.EMAIL, "phones")) {
      settingIds.add(shownSettingId(profilePropertyService, name, createdSettings));
    }
    Profile profile = johnIdentity.getProfile();
    profile.setProperty(Profile.POSITION, "Architect");
    profile.setProperty(Profile.DISPLAYED_EMAIL, "john@example.com");
    profile.setProperty(Profile.DISPLAYED_PHONE, "+33 1 42");
    identityManager.updateProfile(profile);
    ConversationState previousState = ConversationState.getCurrent();
    try {
      String link = popoverLiteral(LinkProvider.getProfileLink("john", "classic"));
      assertEquals("Architect", popoverValue(link, "position"));
      assertEquals("john@example.com", popoverValue(link, "displayedEmail"));
      assertEquals("+33 1 42", popoverValue(link, "displayedPhone"));

      settingIds.forEach(settingId -> profilePropertyService.hidePropertySetting(johnId, settingId));
      for (String reader : List.of("mary", "john", "root")) {
        startSessionAs(reader);
        link = popoverLiteral(LinkProvider.getProfileLink("john", "classic"));
        assertEquals("", popoverValue(link, "position"));
        assertEquals("", popoverValue(link, "displayedEmail"));
        assertEquals("", popoverValue(link, "displayedPhone"));
      }
    } finally {
      ConversationState.setCurrent(previousState);
      settingIds.forEach(settingId -> profilePropertyService.showPropertySetting(johnId, settingId));
      createdSettings.forEach(setting -> profilePropertyService.deleteProfilePropertySetting(setting.getId()));
      profile.setProperty(Profile.POSITION, null);
      profile.setProperty(Profile.DISPLAYED_EMAIL, null);
      profile.setProperty(Profile.DISPLAYED_PHONE, null);
      identityManager.updateProfile(profile);
    }
  }

  /**
   * The link of an account of a declared kind carries the kind in the
   * popover literal, escaped like the other strings, and the kind's label
   * after the name; a kind no plugin declares, or no kind, carries neither.
   * The test container serves no shared bundle, so the label is its key.
   */
  public void testGetProfileLinkShowsADeclaredAccountKind() {
    Identity johnIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    Profile profile = johnIdentity.getProfile();
    Object previous = profile.getProperty(Profile.ACCOUNT_KIND);
    try {
      profile.setProperty(Profile.ACCOUNT_KIND, TestAccountKindPlugin.KIND);
      identityManager.updateProfile(profile);
      String link = LinkProvider.getProfileLink("john", "classic");
      assertTrue(link, link.contains(",accountKind: '" + TestAccountKindPlugin.KIND + "',"));
      assertTrue(link, link.contains("<span class=\"accountKindFlagClass text-light-color font-weight-regular\"> (accountKind.label." + TestAccountKindPlugin.KIND + ")</span>"));

      profile.setProperty(Profile.ACCOUNT_KIND, "undeclared");
      identityManager.updateProfile(profile);
      link = LinkProvider.getProfileLink("john", "classic");
      assertFalse(link, link.contains("accountKind"));

      profile.removeProperty(Profile.ACCOUNT_KIND);
      identityManager.updateProfile(profile);
      link = LinkProvider.getProfileLink("john", "classic");
      assertFalse(link, link.contains("accountKind"));
    } finally {
      profile.setProperty(Profile.ACCOUNT_KIND, previous);
      identityManager.updateProfile(profile);
    }
  }

  public void testToPopoverValueRoundTripsThroughTheAttributeAndTheJsString() {
    String value = "O'Brien \"the\" \\ <b>&amp;</b>\nnext\u2028line";

    String escaped = LinkProvider.toPopoverValue(value);

    assertFalse(escaped, escaped.matches(".*(?<!\\\\)'.*"));
    assertFalse(escaped, escaped.contains("\""));
    assertFalse(escaped, escaped.contains("<"));
    assertFalse(escaped, escaped.contains(">"));
    assertEquals(value, StringEscapeUtils.unescapeEcmaScript(StringEscapeUtils.unescapeHtml4(escaped)));
    assertEquals("", LinkProvider.toPopoverValue(null));
  }

  /**
   * The link carries a phone its owner shows: the displayed one, else another
   * number of the profile, and none when the phones property is hidden
   */
  public void testGetProfileLinkCarriesAShownPhone() throws Exception {
    ProfilePropertyService profilePropertyService = getContainer().getComponentInstanceOfType(ProfilePropertyService.class);
    Identity johnIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    long johnId = Long.parseLong(johnIdentity.getId());
    List<ProfilePropertySetting> createdSettings = new ArrayList<>();
    long phonesId = shownSettingId(profilePropertyService, "phones", createdSettings);
    long workId = shownSettingId(profilePropertyService, "phones.work", phonesId, createdSettings);
    long homeId = shownSettingId(profilePropertyService, "phones.home", phonesId, createdSettings);
    Profile profile = johnIdentity.getProfile();
    Object previousPhones = profile.getProperty("phones");
    Object previousWork = profile.getProperty("phones.work");
    Map<String, String> work = new HashMap<>(Map.of("key", "phones.work", "value", "+33 1 11"));
    Map<String, String> home = new HashMap<>(Map.of("key", "home", "value", "+33 1 22"));
    try {
      profile.setProperty("phones", new ArrayList<>(List.of(work, home)));
      profile.setProperty(Profile.DISPLAYED_PHONE, "+33 1 11");
      identityManager.updateProfile(profile);
      assertEquals("+33 1 11", linkPhone());

      profilePropertyService.hidePropertySetting(johnId, workId);
      assertEquals("+33 1 22", linkPhone());

      profile.setProperty(Profile.DISPLAYED_PHONE, "+33 1 22");
      identityManager.updateProfile(profile);
      assertEquals("+33 1 22", linkPhone());

      // the only phone is hidden
      profile.setProperty("phones", new ArrayList<>(List.of(work)));
      profile.setProperty(Profile.DISPLAYED_PHONE, "+33 1 11");
      identityManager.updateProfile(profile);
      assertEquals("", linkPhone());

      // however its number is written
      profile.setProperty(Profile.DISPLAYED_PHONE, "+33111");
      identityManager.updateProfile(profile);
      assertEquals("", linkPhone());

      // a number that a shown phone holds too is carried
      profile.setProperty("phones",
                          new ArrayList<>(List.of(work, new HashMap<>(Map.of("key", "home", "value", "+33 1 11")))));
      profile.setProperty(Profile.DISPLAYED_PHONE, "+33 1 11");
      identityManager.updateProfile(profile);
      assertEquals("+33 1 11", linkPhone());

      // a phone held by its own property
      profile.setProperty("phones", new ArrayList<>(List.of(home)));
      profile.setProperty("phones.work", "+33 1 11");
      identityManager.updateProfile(profile);
      assertEquals("+33 1 22", linkPhone());

      // two numbers in one text
      profile.setProperty(Profile.DISPLAYED_PHONE, "+33 1 11 / +33 1 22");
      identityManager.updateProfile(profile);
      assertEquals("+33 1 22", linkPhone());

      // a shown number is carried as it is written
      profile.setProperty(Profile.DISPLAYED_PHONE, "+33122");
      identityManager.updateProfile(profile);
      assertEquals("+33122", linkPhone());

      // with no phone hidden, the displayed text is carried
      profilePropertyService.showPropertySetting(johnId, workId);
      profile.setProperty(Profile.DISPLAYED_PHONE, "+33 9 99");
      identityManager.updateProfile(profile);
      assertEquals("+33 9 99", linkPhone());

      profilePropertyService.showPropertySetting(johnId, workId);
      profilePropertyService.hidePropertySetting(johnId, phonesId);
      assertEquals("", linkPhone());
    } finally {
      List.of(phonesId, workId, homeId).forEach(id -> profilePropertyService.showPropertySetting(johnId, id));
      Collections.reverse(createdSettings);
      createdSettings.forEach(setting -> profilePropertyService.deleteProfilePropertySetting(setting.getId()));
      profile.setProperty("phones", previousPhones);
      profile.setProperty("phones.work", previousWork);
      profile.setProperty(Profile.DISPLAYED_PHONE, null);
      identityManager.updateProfile(profile);
    }
  }

  /**
   * A number is carried only when the field that holds it is shown, whatever
   * its name: a field of the phone type, its sub-fields, and the field the user
   * card displays as phone
   */
  public void testGetProfileLinkCarriesNoNumberOfAPhoneFieldThatIsNotShown() throws Exception {
    ProfilePropertyService profilePropertyService = getContainer().getComponentInstanceOfType(ProfilePropertyService.class);
    SettingService settingService = getContainer().getComponentInstanceOfType(SettingService.class);
    Identity johnIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    long johnId = Long.parseLong(johnIdentity.getId());
    List<ProfilePropertySetting> createdSettings = new ArrayList<>();
    long mobileId = createSetting(profilePropertyService, "mobile", "call", 0L, createdSettings);
    long mobileHomeId = createSetting(profilePropertyService, "mobile.home", "text", mobileId, createdSettings);
    long pagerId = createSetting(profilePropertyService, "pager", "text", 0L, createdSettings);
    Profile profile = johnIdentity.getProfile();
    try {
      profile.setProperty("mobile", "+33 6 11");
      profile.setProperty(Profile.DISPLAYED_PHONE, "+33 6 11");
      identityManager.updateProfile(profile);
      assertEquals("+33 6 11", linkPhone());

      profilePropertyService.hidePropertySetting(johnId, mobileId);
      assertEquals("", linkPhone());
      profilePropertyService.showPropertySetting(johnId, mobileId);

      profile.setProperty("mobile", new ArrayList<>(List.of(new HashMap<>(Map.of("key", "home", "value", "+33 6 22")))));
      profile.setProperty(Profile.DISPLAYED_PHONE, "+33 6 22");
      identityManager.updateProfile(profile);
      assertEquals("+33 6 22", linkPhone());

      profilePropertyService.hidePropertySetting(johnId, mobileHomeId);
      assertEquals("", linkPhone());
      profilePropertyService.showPropertySetting(johnId, mobileHomeId);

      profile.setProperty("pager", "+33 6 33");
      profile.setProperty(Profile.DISPLAYED_PHONE, "+33 6 33");
      identityManager.updateProfile(profile);
      profilePropertyService.hidePropertySetting(johnId, pagerId);
      // a text field holds no phone number until the user card displays it as one
      assertEquals("+33 6 33", linkPhone());
      settingService.set(Context.GLOBAL,
                         USER_CARD_SCOPE,
                         UserCardSettingService.PHONE_KEY,
                         SettingValue.create("pager"));
      // the number of the hidden field gives way to a shown one
      assertEquals("+33 6 22", linkPhone());

      // a field of the phone type comes before the one the user card displays
      profile.setProperty("mobile",
                          new ArrayList<>(List.of(new HashMap<>(Map.of("key", "home", "value", "+33 6 22")),
                                                  new HashMap<>(Map.of("key", "desk", "value", "+33 6 44")))));
      profile.setProperty(Profile.DISPLAYED_PHONE, "+33 6 22");
      identityManager.updateProfile(profile);
      profilePropertyService.showPropertySetting(johnId, pagerId);
      profilePropertyService.hidePropertySetting(johnId, mobileHomeId);
      assertEquals("+33 6 44", linkPhone());
    } finally {
      settingService.remove(Context.GLOBAL, USER_CARD_SCOPE, UserCardSettingService.PHONE_KEY);
      List.of(mobileId, mobileHomeId, pagerId).forEach(id -> profilePropertyService.showPropertySetting(johnId, id));
      Collections.reverse(createdSettings);
      createdSettings.forEach(setting -> profilePropertyService.deleteProfilePropertySetting(setting.getId()));
      profile.setProperty("mobile", null);
      profile.setProperty("pager", null);
      profile.setProperty(Profile.DISPLAYED_PHONE, null);
      identityManager.updateProfile(profile);
    }
  }

  /**
   * The link carries the position, the e-mail address and the phone only while
   * their settings are visible, the e-mail address only while its setting is
   * active, and the position and the e-mail address only while their parent is
   * shown
   */
  public void testGetProfileLinkFollowsTheSettings() throws Exception {
    ProfilePropertyService profilePropertyService = getContainer().getComponentInstanceOfType(ProfilePropertyService.class);
    Identity johnIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    long johnId = Long.parseLong(johnIdentity.getId());
    List<ProfilePropertySetting> createdSettings = new ArrayList<>();
    long positionId = shownSettingId(profilePropertyService, Profile.POSITION, createdSettings);
    long emailId = shownSettingId(profilePropertyService, Profile.EMAIL, createdSettings);
    long phonesId = shownSettingId(profilePropertyService, "phones", createdSettings);
    long parentId = createSetting(profilePropertyService, "contactCard", "text", 0L, createdSettings);
    Profile profile = johnIdentity.getProfile();
    try {
      profile.setProperty(Profile.POSITION, "Architect");
      profile.setProperty(Profile.DISPLAYED_EMAIL, "john@example.com");
      profile.setProperty(Profile.DISPLAYED_PHONE, "+33 1 42");
      identityManager.updateProfile(profile);
      assertLinkCarries("Architect", "john@example.com", "+33 1 42");

      updateSetting(profilePropertyService, positionId, setting -> setting.setVisible(false));
      assertLinkCarries("", "john@example.com", "+33 1 42");
      updateSetting(profilePropertyService, positionId, setting -> setting.setVisible(true));

      updateSetting(profilePropertyService, emailId, setting -> setting.setVisible(false));
      assertLinkCarries("Architect", "", "+33 1 42");
      updateSetting(profilePropertyService, emailId, setting -> setting.setVisible(true));

      updateSetting(profilePropertyService, emailId, setting -> setting.setActive(false));
      assertLinkCarries("Architect", "", "+33 1 42");
      updateSetting(profilePropertyService, emailId, setting -> setting.setActive(true));

      updateSetting(profilePropertyService, phonesId, setting -> setting.setVisible(false));
      assertLinkCarries("Architect", "john@example.com", "");
      updateSetting(profilePropertyService, phonesId, setting -> setting.setVisible(true));

      for (long subFieldId : List.of(positionId, emailId)) {
        updateSetting(profilePropertyService, subFieldId, setting -> setting.setParentId(parentId));
      }
      assertLinkCarries("Architect", "john@example.com", "+33 1 42");
      profilePropertyService.hidePropertySetting(johnId, parentId);
      assertLinkCarries("", "", "+33 1 42");
      profilePropertyService.showPropertySetting(johnId, parentId);
      updateSetting(profilePropertyService, parentId, setting -> setting.setVisible(false));
      assertLinkCarries("", "", "+33 1 42");
    } finally {
      profilePropertyService.showPropertySetting(johnId, parentId);
      for (long settingId : List.of(positionId, emailId, phonesId)) {
        updateSetting(profilePropertyService, settingId, setting -> {
          setting.setVisible(true);
          setting.setActive(true);
          setting.setParentId(null);
        });
      }
      Collections.reverse(createdSettings);
      createdSettings.forEach(setting -> profilePropertyService.deleteProfilePropertySetting(setting.getId()));
      profile.setProperty(Profile.POSITION, null);
      profile.setProperty(Profile.DISPLAYED_EMAIL, null);
      profile.setProperty(Profile.DISPLAYED_PHONE, null);
      identityManager.updateProfile(profile);
    }
  }

  /**
   * A cached activity or comment that mentions a user is rendered again once
   * the user or an administrator changes what is shown, wherever the mention is
   * written
   */
  public void testCachedMentionsFollowWhatIsShown() throws Exception {
    ProfilePropertyService profilePropertyService = getContainer().getComponentInstanceOfType(ProfilePropertyService.class);
    ActivityManager activityManager = getService(ActivityManager.class);
    Identity johnIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    Identity maryIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "mary");
    long johnId = Long.parseLong(johnIdentity.getId());
    List<ProfilePropertySetting> createdSettings = new ArrayList<>();
    long phonesId = shownSettingId(profilePropertyService, "phones", createdSettings);
    Profile profile = johnIdentity.getProfile();
    ConversationState previousState = ConversationState.getCurrent();
    startSessionAs("mary");
    try {
      profile.setProperty(Profile.DISPLAYED_PHONE, "+33 1 42");
      identityManager.updateProfile(profile);

      ExoSocialActivity inTitle = new ExoSocialActivityImpl();
      inTitle.setTitle("Ask @john");
      activityManager.saveActivityNoReturn(maryIdentity, inTitle);
      ExoSocialActivity inBody = new ExoSocialActivityImpl();
      inBody.setTitle("A question");
      inBody.setBody("Ask @john");
      activityManager.saveActivityNoReturn(maryIdentity, inBody);
      ExoSocialActivity inParameter = new ExoSocialActivityImpl();
      inParameter.setTitle("A share");
      inParameter.setTemplateParams(new HashMap<>(Map.of("comment", "Ask @john")));
      activityManager.saveActivityNoReturn(maryIdentity, inParameter);
      ExoSocialActivity comment = new ExoSocialActivityImpl();
      comment.setTitle("Ask @john");
      comment.setUserId(maryIdentity.getId());
      activityManager.saveComment(inTitle, comment);

      Supplier<List<String>> mentionPhones =
                                           () -> List.of(mentionPhone(activityManager.getActivity(inTitle.getId()).getTitle()),
                                                         mentionPhone(activityManager.getActivity(inBody.getId()).getBody()),
                                                         mentionPhone(activityManager.getActivity(inParameter.getId())
                                                                                     .getTemplateParams()
                                                                                     .get("comment")),
                                                         mentionPhone(activityManager.getActivity(comment.getId()).getTitle()));
      List<String> shown = Collections.nCopies(4, "+33 1 42");
      List<String> withheld = Collections.nCopies(4, "");
      assertEquals(shown, mentionPhones.get());

      profilePropertyService.hidePropertySetting(johnId, phonesId);
      assertEquals(withheld, mentionPhones.get());

      profilePropertyService.showPropertySetting(johnId, phonesId);
      assertEquals(shown, mentionPhones.get());

      updateSetting(profilePropertyService, phonesId, setting -> setting.setVisible(false));
      assertEquals(withheld, mentionPhones.get());
      updateSetting(profilePropertyService, phonesId, setting -> setting.setVisible(true));
      assertEquals(shown, mentionPhones.get());
    } finally {
      ConversationState.setCurrent(previousState);
      profilePropertyService.showPropertySetting(johnId, phonesId);
      updateSetting(profilePropertyService, phonesId, setting -> setting.setVisible(true));
      createdSettings.forEach(setting -> profilePropertyService.deleteProfilePropertySetting(setting.getId()));
      profile.setProperty(Profile.DISPLAYED_PHONE, null);
      identityManager.updateProfile(profile);
    }
  }

  /**
   * A cached post that a user liked or commented is loaded again once that user
   * changes what is shown, so that the tag of its answers changes
   */
  public void testCachedPostsOfLikersAndCommentersFollowWhatIsShown() throws Exception {
    ProfilePropertyService profilePropertyService = getContainer().getComponentInstanceOfType(ProfilePropertyService.class);
    ActivityManager activityManager = getService(ActivityManager.class);
    ExoCache<ActivityKey, ActivityData> cache = getService(SocialStorageCacheService.class).getActivityCache();
    Identity johnIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    Identity maryIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "mary");
    long johnId = Long.parseLong(johnIdentity.getId());
    List<ProfilePropertySetting> createdSettings = new ArrayList<>();
    long phonesId = shownSettingId(profilePropertyService, "phones", createdSettings);
    ConversationState previousState = ConversationState.getCurrent();
    startSessionAs("mary");
    try {
      ExoSocialActivity liked = new ExoSocialActivityImpl();
      liked.setTitle("A liked post");
      activityManager.saveActivityNoReturn(maryIdentity, liked);
      activityManager.saveLike(activityManager.getActivity(liked.getId()), johnIdentity);
      ExoSocialActivity commented = new ExoSocialActivityImpl();
      commented.setTitle("A commented post");
      activityManager.saveActivityNoReturn(maryIdentity, commented);
      ExoSocialActivity comment = new ExoSocialActivityImpl();
      comment.setTitle("An answer");
      comment.setUserId(johnIdentity.getId());
      activityManager.saveComment(commented, comment);
      ExoSocialActivity other = new ExoSocialActivityImpl();
      other.setTitle("Another post");
      activityManager.saveActivityNoReturn(maryIdentity, other);

      List.of(liked, commented, other).forEach(activity -> activityManager.getActivity(activity.getId()));
      assertTrue(ArrayUtils.contains(cache.get(new ActivityKey(liked.getId())).getLikes(), johnIdentity.getId()));
      assertTrue(ArrayUtils.contains(cache.get(new ActivityKey(commented.getId())).getCommenters(), johnIdentity.getId()));
      assertNotNull(cache.get(new ActivityKey(other.getId())));

      profilePropertyService.hidePropertySetting(johnId, phonesId);
      assertNull(cache.get(new ActivityKey(liked.getId())));
      assertNull(cache.get(new ActivityKey(commented.getId())));
      assertNotNull(cache.get(new ActivityKey(other.getId())));
    } finally {
      ConversationState.setCurrent(previousState);
      profilePropertyService.showPropertySetting(johnId, phonesId);
      createdSettings.forEach(setting -> profilePropertyService.deleteProfilePropertySetting(setting.getId()));
    }
  }

  private static String mentionPhone(String text) {
    return popoverValue(popoverLiteral(text), "displayedPhone");
  }

  private void assertLinkCarries(String position, String email, String phone) {
    String link = popoverLiteral(LinkProvider.getProfileLink("john", "classic"));
    assertEquals(position, popoverValue(link, "position"));
    assertEquals(email, popoverValue(link, "displayedEmail"));
    assertEquals(phone, popoverValue(link, "displayedPhone"));
  }

  /** Updates a copy of the setting, as an administrator's form posts one */
  private void updateSetting(ProfilePropertyService profilePropertyService,
                             long settingId,
                             Consumer<ProfilePropertySetting> change) {
    ProfilePropertySetting setting = new ProfilePropertySetting();
    BeanUtils.copyProperties(profilePropertyService.getProfileSettingById(settingId), setting);
    change.accept(setting);
    profilePropertyService.updatePropertySetting(setting);
  }

  private long createSetting(ProfilePropertyService profilePropertyService,
                             String name,
                             String type,
                             long parentId,
                             List<ProfilePropertySetting> createdSettings) throws Exception {
    ProfilePropertySetting setting = new ProfilePropertySetting();
    setting.setPropertyName(name);
    setting.setActive(true);
    setting.setVisible(true);
    setting.setEditable(true);
    setting.setPropertyType(type);
    setting.setParentId(parentId);
    setting = profilePropertyService.createPropertySetting(setting);
    createdSettings.add(setting);
    return setting.getId();
  }

  private String linkPhone() {
    return popoverValue(popoverLiteral(LinkProvider.getProfileLink("john", "classic")), "displayedPhone");
  }

  private long shownSettingId(ProfilePropertyService profilePropertyService,
                              String name,
                              List<ProfilePropertySetting> createdSettings) throws Exception {
    return shownSettingId(profilePropertyService, name, 0L, createdSettings);
  }

  private long shownSettingId(ProfilePropertyService profilePropertyService,
                              String name,
                              long parentId,
                              List<ProfilePropertySetting> createdSettings) throws Exception {
    ProfilePropertySetting setting = profilePropertyService.getProfileSettingByName(name);
    if (setting == null) {
      setting = new ProfilePropertySetting();
      setting.setPropertyName(name);
      setting.setActive(true);
      setting.setVisible(true);
      setting.setEditable(true);
      setting.setPropertyType("text");
      setting.setParentId(parentId);
      setting = profilePropertyService.createPropertySetting(setting);
      createdSettings.add(setting);
    }
    return setting.getId();
  }

  private static String popoverLiteral(String link) {
    Matcher attribute = Pattern.compile("v-identity-popover=\"([^\"]*)\"").matcher(link);
    assertTrue(link, attribute.find());
    return StringEscapeUtils.unescapeHtml4(attribute.group(1));
  }

  private static String popoverValue(String literal, String key) {
    Matcher entry = Pattern.compile(key + ": '((?:[^'\\\\]|\\\\.)*)'").matcher(literal);
    assertTrue(literal, entry.find());
    return StringEscapeUtils.unescapeEcmaScript(entry.group(1));
  }
}
