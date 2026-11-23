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
package io.meeds.social.security.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.env.MapPropertySource;

import org.exoplatform.portal.Constants;
import org.exoplatform.portal.branding.BrandingService;
import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.cache.ExoCache;
import org.exoplatform.services.mail.MailService;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.User;
import org.exoplatform.services.organization.UserHandler;
import org.exoplatform.services.organization.UserProfile;
import org.exoplatform.services.organization.UserProfileHandler;
import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.web.security.security.SecureRandomService;

import io.meeds.social.core.mail.BrandedEmailSender;

@RunWith(MockitoJUnitRunner.Silent.class)
public class EmailChangeEmailOtpPluginTest {

  private static final String       OTP_CODE  = "123456";

  private static final String       NEW_EMAIL = "john.new@example.org";

  private static final String       CACHE_KEY = "emailChange:john";

  private static final EmailChangeOtpPlugin.AddressCheck<String> ACCEPT = email -> null;

  @Mock
  private CacheService              cacheService;

  @Mock
  private SecureRandomService       secureRandomService;

  @Mock
  private OrganizationService       organizationService;

  @Mock
  private ResourceBundleService     resourceBundleService;

  @Mock
  private BrandingService           brandingService;

  @Mock
  private MailService               mailService;

  @Mock
  private SecureRandom              secureRandom;

  @Mock
  private ExoCache<String, String>  otpCache;

  @Mock
  private ExoCache<String, String>  otpSendLockCache;

  @Mock
  private ExoCache<String, String>  tentativesCache;

  @Mock
  private UserHandler               userHandler;

  @Mock
  private UserProfileHandler        userProfileHandler;

  @Mock
  private User                      user;

  @Mock
  private UserProfile               userProfile;

  @Spy
  @InjectMocks
  private BrandedEmailSender        brandedEmailSender;

  @InjectMocks
  private EmailChangeEmailOtpPlugin plugin;

  @Before
  @SuppressWarnings({ "rawtypes", "unchecked" })
  public void setUp() throws Exception {
    plugin.setOtpTtl(5);
    plugin.setOtpLength(6);
    plugin.setSendInterval(60);
    plugin.setMaxAttempts(5);
    plugin.setAttemptsTtl(5);
    plugin.setEmailChangeEmailBodyPath("assets/email-change-otp-email-content.html");
    plugin.setEmailChangeNoticeBodyPath("assets/email-change-notice-email-content.html");
    plugin.setBrandedEmailSender(brandedEmailSender);
    when(cacheService.getCacheInstance("otp.email")).thenReturn((ExoCache) otpCache); // NOSONAR
    when(cacheService.getCacheInstance("otp.email.sendLock")).thenReturn((ExoCache) otpSendLockCache); // NOSONAR
    when(cacheService.getCacheInstance("otp.emailChange.tentatives")).thenReturn((ExoCache) tentativesCache); // NOSONAR
    when(secureRandomService.getSecureRandom()).thenReturn(secureRandom);
    when(secureRandom.nextLong(anyLong(), anyLong())).thenReturn(123456L);

    when(organizationService.getUserHandler()).thenReturn(userHandler);
    when(organizationService.getUserProfileHandler()).thenReturn(userProfileHandler);

    when(userHandler.findUserByName("john")).thenReturn(user);
    when(user.getEmail()).thenReturn("john@example.com");
    when(user.getDisplayName()).thenReturn("John Doe");

    when(userProfileHandler.findUserProfileByName("john")).thenReturn(userProfile);
    when(userProfile.getAttribute(Constants.USER_LANGUAGE)).thenReturn("en");

    when(resourceBundleService.getSharedString(anyString(), any())).thenReturn("TranslatedText");
    when(brandingService.getCompanyName()).thenReturn("MyCompany");
    when(brandingService.getThemeStyle()).thenReturn(Collections.singletonMap("primaryColor", "#123456"));

    Session mockSession = Session.getInstance(new Properties());
    when(mailService.getMailSession()).thenReturn(mockSession);

    doNothing().when(mailService).sendMessage(any(MimeMessage.class));
  }

  @Test
  public void testGetNameAndCanUse() {
    assertEquals("emailChange", plugin.getName());
    assertEquals(EmailChangeOtpPlugin.NAME, plugin.getName());
    assertTrue(plugin.canUse("anyUser"));
  }

  /**
   * The notice goes to the former address, holds no code, and touches neither
   * the code nor the send lock of the method
   */
  @Test
  public void testSendChangeNoticeGoesToTheFormerAddress() throws Exception {
    plugin.sendChangeNotice("john", " john.former@example.org ");

    verify(resourceBundleService).getSharedString(eq("social.emailChange.notice.email.subject"), any());
    verify(resourceBundleService).getSharedString(eq("social.emailChange.notice.email.label.changed"), any());
    verify(resourceBundleService).getSharedString(eq("social.emailChange.notice.email.label.notRequested"), any());
    ArgumentCaptor<MimeMessage> messageCaptor = ArgumentCaptor.forClass(MimeMessage.class);
    verify(mailService).sendMessage(messageCaptor.capture());
    MimeMessage message = messageCaptor.getValue();
    assertEquals("john.former@example.org", InternetAddress.toString(message.getAllRecipients()));
    String body = String.valueOf(message.getContent());
    assertFalse("All i18n placeholders should be resolved", body.contains("${"));
    verify(otpCache, never()).put(anyString(), anyString());
    verify(otpSendLockCache, never()).put(anyString(), anyString());
  }

  /**
   * A mail server failure is logged and never thrown: the change the user
   * confirmed with both codes stands; no former address, no notice
   */
  @Test
  public void testSendChangeNoticeFailureIsNotThrown() throws Exception {
    plugin.sendChangeNotice("john", " ");
    plugin.sendChangeNotice("john", null);
    verify(brandedEmailSender, never()).getUserLang(anyString());

    doThrow(new MessagingException("down")).when(mailService).sendMessage(any(MimeMessage.class));
    plugin.sendChangeNotice("john", "john.former@example.org");
    verify(mailService, times(1)).sendMessage(any(MimeMessage.class));
  }

  /**
   * The code goes to the new address only, never to the address of the
   * account, and is stored bound to that address under this method's key
   */
  @Test
  public void testGenerateOtpCodeSendsToTheNewAddressOnly() throws Exception {
    long before = System.currentTimeMillis();
    assertNull(plugin.generateOtpCode("john", " " + NEW_EMAIL + " ", ACCEPT));

    ArgumentCaptor<String> storedCode = ArgumentCaptor.forClass(String.class);
    verify(otpCache).put(eq(CACHE_KEY), storedCode.capture());
    assertEquals(OTP_CODE + ":" + NEW_EMAIL, valueOf(storedCode.getValue()));
    assertLivesUntil(storedCode.getValue(), before, 5 * 60);
    ArgumentCaptor<String> sendLock = ArgumentCaptor.forClass(String.class);
    verify(otpSendLockCache).put(eq(CACHE_KEY), sendLock.capture());
    assertLivesUntil(sendLock.getValue(), before, 60);
    verify(resourceBundleService).getSharedString(eq("social.emailChange.otp.email.subject"), any());
    verify(resourceBundleService).getSharedString(eq("social.emailChange.otp.email.label.requestReminder"), any());
    verify(resourceBundleService).getSharedString(eq("social.emailChange.otp.email.label.confirmMessage"), any());
    verify(resourceBundleService).getSharedString(eq("social.emailChange.otp.email.label.notRequested"), any());

    ArgumentCaptor<MimeMessage> messageCaptor = ArgumentCaptor.forClass(MimeMessage.class);
    verify(mailService).sendMessage(messageCaptor.capture());
    MimeMessage message = messageCaptor.getValue();
    assertEquals(NEW_EMAIL, InternetAddress.toString(message.getAllRecipients()));
    String body = String.valueOf(message.getContent());
    assertTrue("OTP code should be injected in the email body", body.contains(OTP_CODE));
    assertTrue("User full name should be injected in the email body", body.contains("John Doe"));
    assertFalse("All i18n placeholders should be resolved", body.contains("${"));
  }

  /**
   * The generic send, which names no address, never mails a code of this
   * method, nor stores one
   */
  @Test
  public void testGenericSendIsRefused() throws Exception {
    assertThrows(IllegalArgumentException.class, () -> plugin.generateOtpCode("john"));
    verify(otpSendLockCache, never()).put(anyString(), anyString());
    assertThrows(IllegalArgumentException.class, () -> plugin.generateOtpCode("john", " ", ACCEPT));
    assertThrows(IllegalArgumentException.class, () -> plugin.generateOtpCode("john", null, ACCEPT));
    verify(otpCache, never()).put(anyString(), anyString());
    verify(mailService, never()).sendMessage(any(MimeMessage.class));
  }

  /**
   * The send lock is the user's, whatever the address: a user cannot mail
   * another address before the send interval is over, and the address is not
   * even checked meanwhile
   */
  @Test
  public void testSendLockHoldsWhateverTheAddress() throws Exception {
    when(otpSendLockCache.get(CACHE_KEY)).thenReturn(String.valueOf(System.currentTimeMillis() + 60000));
    AtomicInteger checks = new AtomicInteger();
    EmailChangeOtpPlugin.AddressCheck<String> countingCheck = email -> {
      checks.incrementAndGet();
      return null;
    };
    assertThrows(IllegalStateException.class, () -> plugin.generateOtpCode("john", NEW_EMAIL, countingCheck));
    assertThrows(IllegalStateException.class, () -> plugin.generateOtpCode("john", "another@example.org", countingCheck));
    assertEquals(0, checks.get());
    verify(otpCache, never()).put(anyString(), anyString());
    verify(mailService, never()).sendMessage(any(MimeMessage.class));
  }

  /**
   * The lock is taken before the address is checked, and kept when the check
   * refuses it: a second request within the send interval is refused as
   * throttled without checking its address, so the refusals of the check
   * are rate-limited like a send
   */
  @Test
  public void testRefusedAddressTakesTheSendLock() throws Exception {
    Map<String, String> sendLocks = new HashMap<>();
    when(otpSendLockCache.get(anyString())).thenAnswer(invocation -> sendLocks.get(invocation.getArgument(0)));
    doAnswer(invocation -> sendLocks.put(invocation.getArgument(0), invocation.getArgument(1))).when(otpSendLockCache)
                                                                                                 .put(anyString(), anyString());
    AtomicInteger checks = new AtomicInteger();
    String refusal = plugin.generateOtpCode("john", "used@example.org", email -> {
      assertTrue("The lock is taken before the address is checked", sendLocks.containsKey(CACHE_KEY));
      checks.incrementAndGet();
      return "ALREADY_EXISTS";
    });
    assertEquals("ALREADY_EXISTS", refusal);
    assertEquals(1, checks.get());
    assertTrue(sendLocks.containsKey(CACHE_KEY));

    assertThrows(IllegalStateException.class, () -> plugin.generateOtpCode("john", NEW_EMAIL, email -> {
      checks.incrementAndGet();
      return null;
    }));
    assertEquals("The address of a throttled request is not checked", 1, checks.get());
    verify(otpCache, never()).put(anyString(), anyString());
    verify(mailService, never()).sendMessage(any(MimeMessage.class));
  }

  /**
   * A mail that fails releases the lock and drops the code: no code was
   * received, so the user may ask again at once
   */
  @Test
  public void testAFailedSendReleasesTheSendLock() throws Exception {
    Map<String, String> sendLocks = new HashMap<>();
    when(otpSendLockCache.get(anyString())).thenAnswer(invocation -> sendLocks.get(invocation.getArgument(0)));
    doAnswer(invocation -> sendLocks.put(invocation.getArgument(0), invocation.getArgument(1))).when(otpSendLockCache)
                                                                                                 .put(anyString(), anyString());
    doAnswer(invocation -> sendLocks.remove(invocation.getArgument(0))).when(otpSendLockCache).remove(anyString());
    Map<String, String> codes = new HashMap<>();
    when(otpCache.get(anyString())).thenAnswer(invocation -> codes.get(invocation.getArgument(0)));
    doAnswer(invocation -> codes.put(invocation.getArgument(0), invocation.getArgument(1))).when(otpCache)
                                                                                         .put(anyString(), anyString());
    doAnswer(invocation -> codes.remove(invocation.getArgument(0))).when(otpCache).remove(anyString());
    doThrow(new MessagingException("mail server down")).when(mailService).sendMessage(any(MimeMessage.class));

    assertThrows(Exception.class, () -> plugin.generateOtpCode("john", NEW_EMAIL, ACCEPT));
    assertFalse("the lock is released", sendLocks.containsKey(CACHE_KEY));
    assertFalse("the code is dropped", codes.containsKey(CACHE_KEY));

    doNothing().when(mailService).sendMessage(any(MimeMessage.class));
    assertNull("a new request is accepted at once", plugin.generateOtpCode("john", NEW_EMAIL, ACCEPT));
    assertTrue(sendLocks.containsKey(CACHE_KEY));
  }

  /**
   * A code validates bound to the address it was sent to only: neither alone
   * nor bound to another address. A wrong code keeps the send lock.
   */
  @Test
  public void testValidateOtpIsBoundToTheAddress() {
    when(otpCache.get(CACHE_KEY)).thenReturn(live(OTP_CODE + ":" + NEW_EMAIL));

    assertTrue(plugin.validateOtp("john", EmailChangeOtpPlugin.bindCode(OTP_CODE, NEW_EMAIL)));
    assertTrue(plugin.validateOtp("john", EmailChangeOtpPlugin.bindCode(OTP_CODE, "John.New@Example.org")));
    assertFalse(plugin.validateOtp("john", OTP_CODE));
    assertFalse(plugin.validateOtp("john", EmailChangeOtpPlugin.bindCode(OTP_CODE, "shared.mailbox@example.org")));
    assertFalse(plugin.validateOtp("john", EmailChangeOtpPlugin.bindCode("654321", NEW_EMAIL)));
    verify(otpSendLockCache, never()).remove(anyString());
  }

  /**
   * The wrong guesses are bounded as the OTP service bounds the other methods:
   * a valid code clears the count, the code is dropped at the limit, and every
   * code is refused, a new one included, until the count expires
   */
  @Test
  public void testWrongGuessesDropTheCodeAtTheLimit() throws Exception {
    Map<String, String> codes = stubOtpCache(new HashMap<>());
    Map<String, String> counts = stubTentativesCache(new HashMap<>());
    plugin.setMaxAttempts(3);
    String sentCode = EmailChangeOtpPlugin.bindCode(OTP_CODE, NEW_EMAIL);
    String wrongCode = EmailChangeOtpPlugin.bindCode("654321", NEW_EMAIL);

    assertNull(plugin.generateOtpCode("john", NEW_EMAIL, ACCEPT));
    assertFalse(plugin.validateOtp("john", wrongCode));
    assertFalse(plugin.validateOtp("john", wrongCode));
    assertTrue("Below the limit, the code still validates", plugin.validateOtp("john", sentCode));
    assertFalse("A valid code clears the count", counts.containsKey("john"));

    assertFalse(plugin.validateOtp("john", wrongCode));
    assertFalse(plugin.validateOtp("john", wrongCode));
    assertTrue(codes.containsKey(CACHE_KEY));
    assertFalse(plugin.validateOtp("john", wrongCode));
    assertFalse("At the limit, the code is dropped", codes.containsKey(CACHE_KEY));
    assertEquals(3, countOf(counts.get("john")));

    assertNull(plugin.generateOtpCode("john", NEW_EMAIL, ACCEPT));
    assertTrue(codes.containsKey(CACHE_KEY));
    assertFalse("A new code does not start the count again", plugin.validateOtp("john", sentCode));
    assertEquals("A refused guess is not counted", 3, countOf(counts.get("john")));

    counts.put("john", (System.currentTimeMillis() - 1) + ":3"); // the count expired
    assertTrue("Once the count expires, the code validates", plugin.validateOtp("john", sentCode));
  }

  /**
   * A new send keeps the count of the wrong guesses made at the code it
   * replaces
   */
  @Test
  public void testANewSendKeepsTheCount() throws Exception {
    Map<String, String> codes = stubOtpCache(new HashMap<>());
    Map<String, String> counts = stubTentativesCache(new HashMap<>());
    plugin.setMaxAttempts(3);
    String wrongCode = EmailChangeOtpPlugin.bindCode("654321", NEW_EMAIL);

    assertNull(plugin.generateOtpCode("john", NEW_EMAIL, ACCEPT));
    assertFalse(plugin.validateOtp("john", wrongCode));
    assertFalse(plugin.validateOtp("john", wrongCode));
    assertNull(plugin.generateOtpCode("john", NEW_EMAIL, ACCEPT));
    assertEquals(2, countOf(counts.get("john")));
    assertFalse(plugin.validateOtp("john", wrongCode));
    assertFalse("The third wrong guess, on the new code, reaches the limit", codes.containsKey(CACHE_KEY));
  }

  /**
   * The count lives {@code meeds.apiKey.otp.maxTentatives.ttl} minutes after
   * the last wrong guess, in a cache of this method's own: the expiry is stored
   * with the count, so the cache's own lifetime is left as declared
   */
  @Test
  public void testTheCountLivesTheTentativesTtl() {
    EmailChangeEmailOtpPlugin configured = loadPlugin(Map.of("meeds.apiKey.otp.maxTentatives.ttl", "7"));
    long before = System.currentTimeMillis();
    assertFalse(configured.validateOtp("john", EmailChangeOtpPlugin.bindCode("654321", NEW_EMAIL)));
    ArgumentCaptor<String> storedCount = ArgumentCaptor.forClass(String.class);
    verify(tentativesCache).put(eq("john"), storedCount.capture());
    assertEquals(1, countOf(storedCount.getValue()));
    assertLivesUntil(storedCount.getValue(), before, 420);
    verify(tentativesCache, never()).setLiveTime(anyLong());
  }

  /**
   * A count past its expiry counts no attempt, whether the cache still holds
   * it or not
   */
  @Test
  public void testAnExpiredCountCountsNothing() throws Exception {
    stubOtpCache(new HashMap<>());
    Map<String, String> counts = stubTentativesCache(new HashMap<>());
    plugin.setMaxAttempts(3);
    assertNull(plugin.generateOtpCode("john", NEW_EMAIL, ACCEPT));
    counts.put("john", (System.currentTimeMillis() - 1) + ":3");
    assertTrue(plugin.validateOtp("john", EmailChangeOtpPlugin.bindCode(OTP_CODE, NEW_EMAIL)));
  }

  /**
   * A count stored without its expiry, which nothing writes, counts no attempt:
   * it would otherwise outlive the attempts window
   */
  @Test
  public void testACountWithoutItsExpiryCountsNothing() throws Exception {
    stubOtpCache(new HashMap<>());
    Map<String, String> counts = stubTentativesCache(new HashMap<>());
    plugin.setMaxAttempts(3);
    assertNull(plugin.generateOtpCode("john", NEW_EMAIL, ACCEPT));
    counts.put("john", "3");
    assertTrue(plugin.validateOtp("john", EmailChangeOtpPlugin.bindCode(OTP_CODE, NEW_EMAIL)));
  }

  /**
   * Concurrent wrong guesses are counted one by one: sent together, they still
   * drop the code at the limit
   */
  @Test
  public void testConcurrentWrongGuessesDropTheCode() throws Exception {
    Map<String, String> codes = stubOtpCache(new ConcurrentHashMap<>());
    Map<String, String> counts = new ConcurrentHashMap<>();
    when(tentativesCache.get(anyString())).thenAnswer(invocation -> {
      String value = counts.get(invocation.getArgument(0));
      Thread.sleep(20); // widens the window between the read and the write
      return value;
    });
    doAnswer(invocation -> counts.put(invocation.getArgument(0), invocation.getArgument(1))).when(tentativesCache)
                                                                                           .put(anyString(), anyString());
    plugin.setMaxAttempts(3);
    assertNull(plugin.generateOtpCode("john", NEW_EMAIL, ACCEPT));

    String wrongCode = EmailChangeOtpPlugin.bindCode("654321", NEW_EMAIL);
    ExecutorService executor = Executors.newFixedThreadPool(3);
    try {
      CountDownLatch start = new CountDownLatch(1);
      List<Future<Boolean>> guesses = new ArrayList<>();
      for (int i = 0; i < 3; i++) {
        guesses.add(executor.submit(() -> {
          start.await();
          return plugin.validateOtp("john", wrongCode);
        }));
      }
      start.countDown();
      for (Future<Boolean> guess : guesses) {
        assertFalse(guess.get());
      }
    } finally {
      executor.shutdownNow();
    }
    assertFalse("Three concurrent wrong guesses reach the limit of three", codes.containsKey(CACHE_KEY));
  }

  @Test
  public void testValidateOtpIgnoresOtherPurposeCodes() {
    when(otpCache.get("email:john")).thenReturn(live(OTP_CODE + ":" + NEW_EMAIL));
    when(otpCache.get("accountDeactivationEmail:john")).thenReturn(OTP_CODE);
    assertFalse(plugin.validateOtp("john", OTP_CODE));
    assertFalse(plugin.validateOtp("john", EmailChangeOtpPlugin.bindCode(OTP_CODE, NEW_EMAIL)));
  }

  @Test
  public void testConsumeOtpRemovesTheBoundCodeOnce() {
    String boundCode = EmailChangeOtpPlugin.bindCode(OTP_CODE, NEW_EMAIL);
    Map<String, String> codes = stubOtpCache(new HashMap<>());
    codes.put(CACHE_KEY, live(boundCode));
    assertTrue(plugin.consumeOtp("john", boundCode));
    assertFalse("A consumed code is gone for a concurrent request", plugin.consumeOtp("john", boundCode));
    assertFalse(codes.containsKey(CACHE_KEY));
  }

  /**
   * The bound value is unambiguous: a typed code holding anything but digits
   * binds to nothing, so no code and address pair can rebuild the value of
   * another address
   */
  @Test
  public void testBindCode() {
    assertEquals("123456:john.new@example.org", EmailChangeOtpPlugin.bindCode("123456", " John.New@Example.org "));
    assertNull(EmailChangeOtpPlugin.bindCode("123456:x", "john.new@example.org"));
    assertNull(EmailChangeOtpPlugin.bindCode("", "john.new@example.org"));
    assertNull(EmailChangeOtpPlugin.bindCode(null, "john.new@example.org"));
    assertNull(EmailChangeOtpPlugin.bindCode("123456", " "));
    assertNull(EmailChangeOtpPlugin.bindCode("123456", null));
    assertNotEquals(EmailChangeOtpPlugin.bindCode("123456", "a@example.org"),
                    EmailChangeOtpPlugin.bindCode("123456", "b@example.org"));
  }

  /**
   * The timing comes from the configuration of the email OTP, the template
   * from its own property
   */
  @Test
  public void testSettingsFollowTheEmailOtpConfiguration() {
    EmailChangeEmailOtpPlugin defaults = loadPlugin(Collections.emptyMap());
    assertEquals(60, defaults.getSendIntervalSeconds());
    assertEquals(5, defaults.getCodeTtlMinutes());
    assertEquals(5, defaults.getMaxAttempts());
    assertEquals(5, defaults.getAttemptsTtl());
    assertEquals("assets/email-change-otp-email-content.html", defaults.getEmailBodyPath());

    EmailChangeEmailOtpPlugin configured = loadPlugin(Map.of("meeds.apiKey.otp.email.sendInterval", "90",
                                                             "meeds.apiKey.otp.email.ttl", "7",
                                                             "meeds.apiKey.otp.maxTentatives.count", "3",
                                                             "meeds.apiKey.otp.maxTentatives.ttl", "9",
                                                             "meeds.emailChange.otp.email.templatePath", "custom.html"));
    assertEquals(90, configured.getSendIntervalSeconds());
    assertEquals(7, configured.getCodeTtlMinutes());
    assertEquals(3, configured.getMaxAttempts());
    assertEquals(9, configured.getAttemptsTtl());
    assertEquals("custom.html", configured.getEmailBodyPath());
  }

  private Map<String, String> stubOtpCache(Map<String, String> codes) {
    when(otpCache.get(anyString())).thenAnswer(invocation -> codes.get(invocation.getArgument(0)));
    doAnswer(invocation -> codes.put(invocation.getArgument(0), invocation.getArgument(1))).when(otpCache)
                                                                                         .put(anyString(), anyString());
    when(otpCache.remove(anyString())).thenAnswer(invocation -> codes.remove(invocation.getArgument(0)));
    return codes;
  }

  private Map<String, String> stubTentativesCache(Map<String, String> counts) {
    when(tentativesCache.get(anyString())).thenAnswer(invocation -> counts.get(invocation.getArgument(0)));
    doAnswer(invocation -> counts.put(invocation.getArgument(0), invocation.getArgument(1))).when(tentativesCache)
                                                                                           .put(anyString(), anyString());
    when(tentativesCache.remove(anyString())).thenAnswer(invocation -> counts.remove(invocation.getArgument(0)));
    return counts;
  }

  /** A stored value whose expiry is a minute ahead */
  private static String live(String value) {
    return (System.currentTimeMillis() + 60000) + ":" + value;
  }

  /** The value stored after its expiry */
  private static String valueOf(String storedValue) {
    return storedValue.substring(storedValue.indexOf(':') + 1);
  }

  private static long countOf(String storedCount) {
    return Long.parseLong(valueOf(storedCount));
  }

  private static void assertLivesUntil(String storedValue, long before, long seconds) {
    int separator = storedValue.indexOf(':');
    long expiry = Long.parseLong(separator < 0 ? storedValue : storedValue.substring(0, separator));
    assertTrue("expires " + seconds + "s after the write: " + storedValue,
               expiry >= before + seconds * 1000 && expiry <= System.currentTimeMillis() + seconds * 1000);
  }

  private EmailChangeEmailOtpPlugin loadPlugin(Map<String, Object> properties) {
    try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
      context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", properties));
      context.registerBean(PropertySourcesPlaceholderConfigurer.class);
      // Ready-made singletons: the mocks themselves get no injection
      context.getBeanFactory().registerSingleton("cacheService", cacheService);
      context.getBeanFactory().registerSingleton("secureRandomService", secureRandomService);
      context.getBeanFactory().registerSingleton("resourceBundleService", resourceBundleService);
      context.getBeanFactory().registerSingleton("brandedEmailSender", mock(BrandedEmailSender.class));
      context.registerBean(EmailChangeEmailOtpPlugin.class);
      context.refresh();
      return context.getBean(EmailChangeEmailOtpPlugin.class);
    }
  }

  @Test
  public void testACodeRequestedWhileAnotherIsBeingSentIsRefused() throws Exception {
    Map<String, String> sendLocks = new ConcurrentHashMap<>();
    when(otpSendLockCache.get(anyString())).thenAnswer(invocation -> sendLocks.get(invocation.getArgument(0, String.class)));
    doAnswer(invocation -> sendLocks.put(invocation.getArgument(0, String.class),
                                         invocation.getArgument(1, String.class))).when(otpSendLockCache)
                                                                                    .put(anyString(), anyString());
    CountDownLatch inSend = new CountDownLatch(1);
    CountDownLatch releaseSend = new CountDownLatch(1);
    AtomicInteger sends = new AtomicInteger();
    doAnswer(invocation -> {
      if (sends.incrementAndGet() == 1) {
        inSend.countDown();
        releaseSend.await(10, TimeUnit.SECONDS);
      }
      return null;
    }).when(mailService).sendMessage(any(MimeMessage.class));

    Thread first = new Thread(() -> {
      try {
        plugin.generateOtpCode("john", NEW_EMAIL, ACCEPT);
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    });
    first.start();
    try {
      assertTrue(inSend.await(10, TimeUnit.SECONDS));
      assertThrows(IllegalStateException.class, () -> plugin.generateOtpCode("john", NEW_EMAIL, ACCEPT));
    } finally {
      releaseSend.countDown();
      first.join(10000);
    }
    assertEquals(1, sends.get());
  }

}
