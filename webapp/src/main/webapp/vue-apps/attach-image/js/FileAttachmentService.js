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

export function saveAttachments(attachmentResource) {
  return fetch(`${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/social/attachments`, {
    headers: {
      'Content-Type': 'application/json'
    },
    method: 'PUT',
    credentials: 'include',
    body: JSON.stringify(attachmentResource)
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    } else {
      return resp.text().catch(() => '').then(text => {
        const error = new Error(`Error updating attachments, response code = ${resp.status}`);
        // The message code of a refused value, which the caller shows through its label
        error.code = resp.status === 400 && /^attachment\.[\w.]+$/.test(text) && text || null;
        throw error;
      });
    }
  });
}

export function getAttachments(objectType, objectId, offset, limit) {
  const formData = new FormData();
  if (offset || offset === 0) {
    formData.append('offset', offset);
  }
  if (limit || limit === 0) {
    formData.append('limit', limit);
  }
  const params = new URLSearchParams(formData).toString();
  return fetch(`${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/social/attachments/${objectType}/${objectId}?${params}`, {
    method: 'GET',
    credentials: 'include',
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    } else {
      throw new Error(`Error retrieving attachments from server, response code = ${resp.status}`);
    }
  });
}

export function createAttachment(attachmentResource) {
  return fetch(`${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/social/attachments`, {
    headers: {
      'Content-Type': 'application/json'
    },
    method: 'POST',
    credentials: 'include',
    body: JSON.stringify(attachmentResource)
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    } else {
      throw new Error('Error saving attachment');
    }
  });
}

export function deleteAttachment(objectType, objectId, fileId) {
  return fetch(`${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/social/attachments/${objectType}/${objectId}/${fileId}`, {
    method: 'DELETE',
    credentials: 'include',
  }).then(resp => {
    if (resp.ok) {
      return resp.text();
    } else {
      throw new Error('Error deleting attachment');
    }
  });
}
