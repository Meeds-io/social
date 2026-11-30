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
package io.meeds.social.core.profileproperty.service;

import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.mock;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.profileproperty.storage.ProfileSettingStorage;
import org.exoplatform.social.core.storage.api.IdentityStorage;

import io.meeds.social.core.identity.service.AccountKindService;

/**
 * A Spring context that scans social and also loads social's test
 * configuration holds two {@link AccountKindService} beans: the
 * {@code @Service} one, named {@code accountKindService}, and the Kernel
 * component of {@code conf/exo.social.component.core-configuration.xml},
 * which the Kernel-Spring bridge publishes under its key. The service's
 * classes are compiled without parameter names, so Spring cannot pick one by
 * the constructor parameter's name: without the qualifier on that parameter,
 * this context fails to start with "required a single bean, but 2 were
 * found".
 */
@SpringBootTest(classes = {
  ProfileFormFieldService.class,
  ProfileFormFieldServiceWiringTest.TwoAccountKindServices.class,
})
@RunWith(SpringRunner.class)
public class ProfileFormFieldServiceWiringTest {

  private static final String     KERNEL_BEAN_NAME = "io.meeds.social.core.identity.service.AccountKindService";

  @MockitoBean
  private ProfileSettingStorage   profileSettingStorage;

  @MockitoBean
  private IdentityStorage         identityStorage;

  @MockitoBean
  private IdentityManager         identityManager;

  @Autowired
  @Qualifier("accountKindService")
  private AccountKindService      accountKindService;

  @Autowired
  @Qualifier(KERNEL_BEAN_NAME)
  private AccountKindService      kernelAccountKindService;

  @Autowired
  private ProfileFormFieldService profileFormFieldService;

  @Test
  public void testAccountKindServiceIsTheServiceBeanWhenTheKernelPublishesAnother() {
    Object injected = ReflectionTestUtils.getField(profileFormFieldService, "accountKindService");
    assertSame(accountKindService, injected);
    assertNotSame(kernelAccountKindService, injected);
  }

  @TestConfiguration
  static class TwoAccountKindServices {

    @Bean("accountKindService")
    AccountKindService accountKindService() {
      return mock(AccountKindService.class);
    }

    @Bean(KERNEL_BEAN_NAME)
    AccountKindService kernelAccountKindService() {
      return mock(AccountKindService.class);
    }
  }

}
