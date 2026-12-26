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
package org.exoplatform.social.core.activity.model;

import java.util.List;
import java.util.Set;

/**
 * The replies of a comment as a preview of the comments displays them: the newest
 * ones only, with the number of all the replies and their authors.
 *
 * @param lastSubComments newest replies of the comment, oldest first
 * @param size            number of all the replies of the comment
 * @param posterIds       identity identifiers of the authors of all the replies
 */
public record SubCommentsPreview(List<ExoSocialActivity> lastSubComments, int size, Set<String> posterIds) {
}
