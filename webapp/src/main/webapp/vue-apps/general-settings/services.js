/*
 * This file is part of the Meeds project (https://meeds.io/).
 * 
 * Copyright (C) 2020 - 2023 Meeds Association contact@meeds.io
 * 
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 * 
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */

import * as languageSettingService from './js/LanguageSettingService.js';
import * as navigationConfigurationService from './js/NavigationConfigurationService.js';
import * as themeService from './js/ThemeService.js';
import * as themePreviewStyle from './js/ThemePreviewStyle.js';
import * as themeSettingsMapper from './js/ThemeSettingsMapper.js';

if (!Vue.prototype.$languageSettingService) {
  window.Object.defineProperty(Vue.prototype, '$languageSettingService', {
    value: languageSettingService,
  });
}
if (!Vue.prototype.$navigationConfigurationService) {
  window.Object.defineProperty(Vue.prototype, '$navigationConfigurationService', {
    value: navigationConfigurationService,
  });
}
if (!Vue.prototype.$themeService) {
  window.Object.defineProperty(Vue.prototype, '$themeService', {
    value: themeService,
  });
}
if (!Vue.prototype.$themePreviewStyle) {
  window.Object.defineProperty(Vue.prototype, '$themePreviewStyle', {
    value: themePreviewStyle,
  });
}
if (!Vue.prototype.$themeSettingsMapper) {
  window.Object.defineProperty(Vue.prototype, '$themeSettingsMapper', {
    value: themeSettingsMapper,
  });
}
