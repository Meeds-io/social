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
package io.meeds.social.portlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

import java.io.PrintWriter;
import java.io.StringWriter;

import javax.portlet.PortletPreferences;
import javax.portlet.ResourceRequest;
import javax.portlet.ResourceResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ActivityStreamPortletTest {

  private static final String SETTING_NAME = "5f0c2c9e-6a1b-4f8e-9d55-0c1a2b3c4d5e";

  @Mock
  private ResourceRequest     request;

  @Mock
  private ResourceResponse    response;

  @Mock
  private PortletPreferences  preferences;

  // a response ignores a content type set once its writer is opened
  @Test
  void theSettingNameIsAnsweredAsPlainText() throws Exception {
    StringWriter body = new StringWriter();
    when(request.getPreferences()).thenReturn(preferences);
    when(preferences.getValue("name", "")).thenReturn(SETTING_NAME);
    when(response.getWriter()).thenReturn(new PrintWriter(body, true));

    new ActivityStreamPortlet().serveResource(request, response);

    InOrder order = inOrder(response);
    order.verify(response).setContentType("text/plain");
    order.verify(response).getWriter();
    assertEquals(SETTING_NAME, body.toString());
  }

}
