/*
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
package org.exoplatform.social.core.storage.cache.selector;

import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.text.StringEscapeUtils;

import org.exoplatform.services.cache.ObjectCacheInfo;
import org.exoplatform.social.core.service.LinkProvider;
import org.exoplatform.social.core.storage.cache.model.data.ActivityData;
import org.exoplatform.social.core.storage.cache.model.key.ActivityKey;

/**
 * A cache selector to purge from cache the activities and comments that show an
 * identity, identified by its id: the ones that record it as mentioned, as
 * commenter or as liker, and the ones whose cached texts carry the popover of
 * its profile link, such as a mention written in the body or in a template
 * parameter only
 */
public class ActivityEmbeddedIdentityCacheSelector extends CacheSelector<ActivityKey, ActivityData> {

  private static final long serialVersionUID = 1L;

  private final String      identityId;

  public ActivityEmbeddedIdentityCacheSelector(final String identityId) {
    this.identityId = identityId;
  }

  @Override
  public boolean select(final ActivityKey key, final ObjectCacheInfo<? extends ActivityData> ocinfo) {
    ActivityData data = ocinfo.get();
    return data != null
        && (ArrayUtils.contains(data.getMentioners(), identityId)
            || ArrayUtils.contains(data.getCommenters(), identityId)
            || ArrayUtils.contains(data.getLikes(), identityId)
            || data.texts().anyMatch(this::carriesPopover));
  }

  private boolean carriesPopover(String text) {
    return text != null
        && text.contains("v-identity-popover")
        && StringEscapeUtils.unescapeHtml4(text).contains(LinkProvider.getPopoverLiteralStart(identityId));
  }

  @Override
  protected Object[] criteria() {
    return new Object[] { identityId };
  }

}
