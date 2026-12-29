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

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.web.security.service.AttemptCountService;

import lombok.Setter;

/**
 * The code of an email change: sent to the new address, never to the address
 * of the account, and stored bound to that address
 * ({@link EmailChangeOtpPlugin#bindCode(String, String)}), so it proves that
 * the user receives mail there and confirms a change to that address only.
 * Generation, TTL, length and send interval are those of
 * {@link EmailOtpPlugin} (the {@code meeds.apiKey.otp.email.*} settings), as
 * are its caches, under the purpose-bound key of this method. The send lock
 * is taken first, on every request, refused ones included, and holds per
 * user whatever the address; a wrong code keeps it. The attempts at the code
 * are counted per user by {@link AttemptCountService}, in the settings store
 * ({@link #validateOtp(String, String)}). Once the change is
 * written, the former address is told of it
 * ({@link #sendChangeNotice(String, String)}).
 */
@Service
public class EmailChangeEmailOtpPlugin extends EmailOtpPlugin implements EmailChangeOtpPlugin {

  private static final Log    LOG                   = ExoLogger.getLogger(EmailChangeEmailOtpPlugin.class);

  /**
   * Name under which the attempts at the code of an email change are counted
   */
  private static final String EMAIL_CHANGE_ATTEMPTS = "otp.emailChange";

  @Autowired
  private AttemptCountService attemptCountService;

  @Value("${meeds.emailChange.otp.email.templatePath:assets/email-change-otp-email-content.html}")
  @Setter
  private String           emailChangeEmailBodyPath;

  @Value("${meeds.emailChange.notice.email.templatePath:assets/email-change-notice-email-content.html}")
  @Setter
  private String           emailChangeNoticeBodyPath;

  @Override
  public String getName() {
    return NAME;
  }

  /**
   * Refused: a code of this method goes to the new address only, which the
   * generic send does not name
   *
   * @throws IllegalArgumentException always
   */
  @Override
  public void generateOtpCode(String userName) {
    throw new IllegalArgumentException("The email change code is sent to the new address only");
  }

  @Override
  public <R> R generateOtpCode(String userName, String newEmail, AddressCheck<R> addressCheck) throws Exception {
    String sendLock = takeSendLock(userName);
    R refusal = addressCheck.check(newEmail);
    if (refusal != null) {
      return refusal;
    }
    if (StringUtils.isBlank(newEmail)) {
      throw new IllegalArgumentException("The new email address is mandatory");
    }
    sendOtpCodeUnderLock(userName, newEmail.trim(), sendLock);
    return null;
  }

  /**
   * Counts the attempt before the code is checked:
   * {@code meeds.apiKey.otp.maxTentatives.count} of them are allowed per user,
   * in a count that lives {@code meeds.apiKey.otp.maxTentatives.ttl} minutes
   * after the last one and that a valid code clears. At the limit the code is
   * dropped, and every code is refused until the count expires: a new send does
   * not start it again. This code has a count of its own, as the OTP service's
   * count is cleared by any valid code and the email change checks the code of
   * the current address in the same request.
   */
  @Override
  public boolean validateOtp(String userName, String otpCode) {
    if (!attemptCountService.countAttempt(userName, EMAIL_CHANGE_ATTEMPTS)) {
      return false;
    }
    boolean valid = super.validateOtp(userName, otpCode);
    if (valid) {
      attemptCountService.resetAttempts(userName, EMAIL_CHANGE_ATTEMPTS);
    } else if (!attemptCountService.hasAttemptsLeft(userName, EMAIL_CHANGE_ATTEMPTS)) {
      getOtpCache().remove(getCacheKey(userName));
    }
    return valid;
  }

  /**
   * Best effort: a mail server failure is logged and never undoes the change
   * the user confirmed with both codes
   */
  @Override
  public void sendChangeNotice(String userName, String formerEmail) {
    if (StringUtils.isBlank(formerEmail)) {
      return;
    }
    try {
      sendEmail(userName, formerEmail.trim(), "social.emailChange.notice.email.subject", emailChangeNoticeBodyPath);
    } catch (Exception e) {
      LOG.warn("Error sending the email change notice of user {} to the former address", userName, e);
    }
  }

  @Override
  public String getEmailBodyPath() {
    return emailChangeEmailBodyPath;
  }

  @Override
  protected String getEmailSubjectKey() {
    return "social.emailChange.otp.email.subject";
  }

  @Override
  protected String getStoredCode(String otpCode, String recipientEmail) {
    return EmailChangeOtpPlugin.bindCode(otpCode, recipientEmail);
  }

}
