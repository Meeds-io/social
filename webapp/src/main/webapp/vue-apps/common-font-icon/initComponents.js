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
import FontIconInput from './components/FontIconInput.vue';
import FontIconDrawer from './components/FontIconDrawer.vue';
import IconImageInput from './components/IconImageInput.vue';
import IconImagePreview from './components/IconImagePreview.vue';
import IconImageUpload from './components/IconImageUpload.vue';

const components = {
  'font-icon-input': FontIconInput,
  'font-icon-drawer': FontIconDrawer,
  'icon-image-input': IconImageInput,
  'icon-image-preview': IconImagePreview,
  'icon-image-upload': IconImageUpload,
};

for (const key in components) {
  Vue.component(key, components[key]);
}
