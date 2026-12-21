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
package org.exoplatform.social.core.jpa.search;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.meeds.social.identity.permission.service.UserPermissionService;
import org.junit.AfterClass;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.MockitoJUnitRunner;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import org.exoplatform.commons.search.es.client.ElasticSearchingClient;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.PropertiesParam;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.manager.IdentityManagerImpl;
import org.exoplatform.social.core.profile.ProfileFilter;
import org.exoplatform.social.core.profileproperty.ProfilePropertyService;
import org.exoplatform.social.core.profileproperty.model.ProfilePropertySetting;
import org.exoplatform.social.core.relationship.model.Relationship;
import org.exoplatform.social.core.search.Sorting;

@RunWith(MockitoJUnitRunner.class)
public class ProfileSearchConnectorTest {
    private ProfileSearchConnector profileSearchConnector;

    private final List<ProfilePropertySetting> registeredSettings = new ArrayList<>();

    @Mock
    private ProfilePropertyService profilePropertyService;

    @Mock
    private UserPermissionService userPermissionService;

    private static final MockedStatic<CommonsUtils> COMMONS_UTILS = mockStatic(CommonsUtils.class);

    @AfterClass
    public static void tearDown() {
      COMMONS_UTILS.close();
    }

    @Test
    public void testSearch() {
        ElasticSearchingClient elasticSearchClient = Mockito.mock(ElasticSearchingClient.class);
        IdentityManagerImpl identityManager = Mockito.mock(IdentityManagerImpl.class);
        profileSearchConnector = new ProfileSearchConnector(getInitParams(), elasticSearchClient, profilePropertyService, userPermissionService);
        ProfileFilter filter = new ProfileFilter();
        Identity identity1 = new Identity("test","usernameee");
        String index = "profile_alias";
        String query = """
          {
             "from" : 0, "size" : 10,
             "sort": {"lastName.raw": {"order": "ASC"}}
          ,
          "query" : {
                "constant_score" : {
                  "filter" : {
                    "bool" :{
                "must": [
                {
                  "query_string" : {
                    "query" : "null",
                    "fields" : ["connections"]
                  }
                }
                ]
               }\s
             }\s
            }
           }
          ,"_source": false
          ,"fields": ["_id"]
          }
          """;
        long offset = 0;
        long limit = 10;
        when(elasticSearchClient.sendRequest(query, index)).thenReturn("{\"took\":39,\"timed_out\":false,\"_shards\":{\"total\":5,\"successful\":5,\"skipped\":0,\"failed\":0},\"hits\":{\"total\":{\"value\":1,\"relation\":\"eq\"},\"max_score\":null,\"hits\":[{\"_index\":\"profile_v2\",\"_type\":\"_doc\",\"_id\":\"6\",\"_score\":null,\"fields\":{\"userName\":[\"test\"]},\"sort\":[\"test\"]}]}}");
        COMMONS_UTILS.when(() -> CommonsUtils.getService(Mockito.any())).thenReturn(identityManager);
        Identity identity = new Identity("username","test");
        Relationship.Type type = Relationship.Type.CONFIRMED;
        List<String> result = profileSearchConnector.search(identity, filter, type, offset, limit);
        Assert.assertEquals(1, result.size());
    }

    @Test
    public void testSearchWithEmail() throws InvocationTargetException, NoSuchMethodException, IllegalAccessException {
        ElasticSearchingClient elasticSearchClient = Mockito.mock(ElasticSearchingClient.class);
        IdentityManagerImpl identityManager = Mockito.mock(IdentityManagerImpl.class);
        Identity identity1 = new Identity("test","test");
        Identity identity2 = new Identity("test2","test2");
        profileSearchConnector = new ProfileSearchConnector(getInitParams(), elasticSearchClient, profilePropertyService, userPermissionService);
        ProfileFilter filter = new ProfileFilter();
        Sorting sorting = new Sorting(Sorting.SortBy.FIRSTNAME, Sorting.OrderBy.DESC);
        Map <String,String> profileSettings = new HashMap<>();
        List<Identity> excludedIdentityList = new ArrayList<>();

        excludedIdentityList.add(identity1);
        excludedIdentityList.add(identity2);
        profileSettings.put("test","test");
        filter.setSearchEmail(true);
        filter.setSearchHiddenEmail(true);
        filter.setSearchUserName(true);
        filter.setName("te-s t");
        filter.setEnabled(true);
        filter.setConnected(true);
        filter.setSorting(sorting);
        filter.setUserType("internal");
        filter.setEnrollmentStatus("notEnrolled");
        filter.setProfileSettings(profileSettings);
        filter.setExcludedIdentityList(excludedIdentityList);
        String index = "profile_alias";
        String query = """
          {
             "from" : 0, "size" : 10,
             "sort": {"firstName.raw": {"order": "DESC"}}
          ,
          "query" : {
                "constant_score" : {
                  "filter" : {
                    "bool" :{
                "must": [
                {
                  "bool": {
                    "should": [
                            {
                              "term": {
                                "external": false
                              }
                            },
                            {
                              "bool": {
                                "must_not": {
                                  "exists": {
                                    "field": "external"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must": {
                                  "exists": {
                                    "field": "lastLoginTime"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must_not": [{
                                  "exists": {
                                    "field": "enrollmentDate"
                                    }
                                  },
                                {
                                  "exists": {
                                    "field": "lastLoginTime"
                                  }
                                }]
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                }      ]
                ,
                "must_not": [
                {
                    "ids" : {
                       "values" : ["null","null"]
                    }
                  }
                ]
                ,
                "filter": [
                {          "query_string": {
                      "query": "( name.whitespace:*te\\\\-s* OR email:*te\\\\-s* OR userName:*te\\\\-s*) AND ( name.whitespace:*t* OR email:*t* OR userName:*t*)"
                    }
                }
                ]
               }\s
             }\s
            }
           }
          ,"_source": false
          ,"fields": ["_id"]
          }
                """;
        long offset = 0;
        long limit = 10;
        when(elasticSearchClient.sendRequest(query, index)).thenReturn("{\"took\":39,\"timed_out\":false,\"_shards\":{\"total\":5,\"successful\":5,\"skipped\":0,\"failed\":0},\"hits\":{\"total\":{\"value\":1,\"relation\":\"eq\"},\"max_score\":null,\"hits\":[{\"_index\":\"profile_v2\",\"_type\":\"_doc\",\"_id\":\"6\",\"_score\":null,\"fields\":{\"userName\":[\"test\"]},\"sort\":[\"test\"]}]}}");
        COMMONS_UTILS.when(() -> CommonsUtils.getService(Mockito.any())).thenReturn(identityManager);

        List<String> result = profileSearchConnector.search(null, filter, null, offset, limit);
        Assert.assertEquals(1, result.size());
    }

    @Test
    public void testSearchWithNameOrUsername() throws InvocationTargetException, NoSuchMethodException, IllegalAccessException {
        ElasticSearchingClient elasticSearchClient = Mockito.mock(ElasticSearchingClient.class);
        profileSearchConnector = new ProfileSearchConnector(getInitParams(), elasticSearchClient, profilePropertyService, userPermissionService);
        IdentityManagerImpl identityManager = Mockito.mock(IdentityManagerImpl.class);
        ProfileFilter filter = new ProfileFilter();
        Sorting sorting = new Sorting(Sorting.SortBy.DATE, Sorting.OrderBy.DESC);
        Map <String,String> profileSettings = new HashMap<>();
        List<Identity> excludedIdentityList = new ArrayList<>();
        Identity identity1 = new Identity("test","test");
        Identity identity2 = new Identity("test2","test2");
        excludedIdentityList.add(identity1);
        excludedIdentityList.add(identity2);
        profileSettings.put("test","test");
        filter.setSearchEmail(false);
        filter.setSearchUserName(false);
        filter.setName("\\\"te-s t\\\"");
        filter.setEnabled(true);
        filter.setConnected(true);
        filter.setSorting(sorting);
        filter.setUserType("external");
        filter.setEnrollmentStatus("noEnrollmentPossible");
        filter.setProfileSettings(profileSettings);
        filter.setExcludedIdentityList(excludedIdentityList);
        filter.setRemoteIds(Collections.singletonList("test"));
        String index = "profile_alias";
        String query = """
          {
             "from" : 0, "size" : 10,
             "sort": {"lastUpdatedDate": {"order": "DESC"}}
          ,
          "query" : {
                "constant_score" : {
                  "filter" : {
                    "bool" :{
                "must": [
                {
                  "bool": {
                    "should": [
                            {
                              "term": {
                                "external": true
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must": {
                                  "exists": {
                                    "field": "lastLoginTime"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must_not": {
                                  "exists": {
                                    "field": "enrollmentDate"
                                    }
                                  },
                                "must": {
                                  "exists": {
                                    "field": "lastLoginTime"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "terms" :{
                    "userName" : ["test"]
                  }\s
                }
                ]
                ,
                "must_not": [
                {
                    "ids" : {
                       "values" : ["null","null"]
                    }
                  }
                ]
                ,
                "filter": [
                {          "query_string": {
                      "query": "( name.whitespace:*\\\\\\\\\\\\\\"te\\\\-s*) AND ( name.whitespace:*t\\\\\\\\\\\\\\"*)"
                    }
                }
                ]
               }\s
             }\s
            }
           }
          ,"_source": false
          ,"fields": ["_id"]
          }
                """;
        when(elasticSearchClient.sendRequest(query, index)).thenReturn("{\"took\":39,\"timed_out\":false,\"_shards\":{\"total\":5,\"successful\":5,\"skipped\":0,\"failed\":0},\"hits\":{\"total\":{\"value\":1,\"relation\":\"eq\"},\"max_score\":null,\"hits\":[{\"_index\":\"profile_v2\",\"_type\":\"_doc\",\"_id\":\"6\",\"_score\":null,\"fields\":{\"userName\":[\"test\"]},\"sort\":[\"test\"]}]}}");
        COMMONS_UTILS.when(() -> CommonsUtils.getService(Mockito.any())).thenReturn(identityManager);
        long offset = 0;
        long limit = 10;
        List<String>  result = profileSearchConnector.search(null, filter, null, offset, limit);
        Assert.assertEquals(1, result.size());

        //when
        filter.setEnrollmentStatus("enrolled");
        query = """
          {
             "from" : 0, "size" : 10,
             "sort": {"lastUpdatedDate": {"order": "DESC"}}
          ,
          "query" : {
                "constant_score" : {
                  "filter" : {
                    "bool" :{
                "must": [
                {
                  "bool": {
                    "should": [
                            {
                              "term": {
                                "external": true
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must": {
                                  "exists": {
                                    "field": "lastLoginTime"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must": {
                                  "exists": {
                                    "field": "enrollmentDate"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "terms" :{
                    "userName" : ["test"]
                  }\s
                }
                ]
                ,
                "must_not": [
                {
                    "ids" : {
                       "values" : ["null","null"]
                    }
                  }
                ]
                ,
                "filter": [
                {          "query_string": {
                      "query": "( name.whitespace:*\\\\\\\\\\\\\\"te\\\\-s*) AND ( name.whitespace:*t\\\\\\\\\\\\\\"*)"
                    }
                }
                ]
               }\s
             }\s
            }
           }
          ,"_source": false
          ,"fields": ["_id"]
          }
          """;
        when(elasticSearchClient.sendRequest(query, index)).thenReturn("{\"took\":39,\"timed_out\":false,\"_shards\":{\"total\":5,\"successful\":5,\"skipped\":0,\"failed\":0},\"hits\":{\"total\":{\"value\":1,\"relation\":\"eq\"},\"max_score\":null,\"hits\":[{\"_index\":\"profile_v2\",\"_type\":\"_doc\",\"_id\":\"6\",\"_score\":null,\"fields\":{\"userName\":[\"test\"]},\"sort\":[\"test\"]}]}}");
        result = profileSearchConnector.search(null, filter, null, offset, limit);
        Assert.assertEquals(1, result.size());
    }

    @Test
    public void testSearchWithProfileSetting() {
        ElasticSearchingClient elasticSearchClient = Mockito.mock(ElasticSearchingClient.class);
        profileSearchConnector = new ProfileSearchConnector(getInitParams(), elasticSearchClient, profilePropertyService, userPermissionService);
        IdentityManagerImpl identityManager = Mockito.mock(IdentityManagerImpl.class);
        ProfileFilter filter = new ProfileFilter();
        Sorting sorting = new Sorting(Sorting.SortBy.DATE, Sorting.OrderBy.DESC);
        ProfilePropertySetting profilePropertySetting = mock(ProfilePropertySetting.class);
        lenient().when(profilePropertySetting.getPropertyName()).thenReturn("testProperty");
        registerSetting("testProperty", profilePropertySetting);
        Map <String,String> profileSettings = new HashMap<>();
        List<Identity> excludedIdentityList = new ArrayList<>();
        Identity identity1 = new Identity("test","test");
        Identity identity2 = new Identity("test2","test2");
        excludedIdentityList.add(identity1);
        excludedIdentityList.add(identity2);
        profileSettings.put("testProperty","valueProperty");
        filter.setSearchEmail(false);
        filter.setSearchUserName(false);
        filter.setName("\\\"te-s t\\\"");
        filter.setEnabled(true);
        filter.setConnected(true);
        filter.setSorting(sorting);
        filter.setUserType("external");
        filter.setEnrollmentStatus("noEnrollmentPossible");
        filter.setProfileSettings(profileSettings);
        filter.setExcludedIdentityList(excludedIdentityList);
        filter.setRemoteIds(Collections.singletonList("test"));
        String index = "profile_alias";
        String query = """
          {
             "from" : 0, "size" : 10,
             "sort": {"lastUpdatedDate": {"order": "DESC"}}
          ,
          "query" : {
                "constant_score" : {
                  "filter" : {
                    "bool" :{
                "must": [
                {
                  "bool": {
                    "should": [
                            {
                              "term": {
                                "external": true
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must": {
                                  "exists": {
                                    "field": "lastLoginTime"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must_not": {
                                  "exists": {
                                    "field": "enrollmentDate"
                                    }
                                  },
                                "must": {
                                  "exists": {
                                    "field": "lastLoginTime"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "terms" :{
                    "userName" : ["test"]
                  }\s
                }
                ]
                ,
                "must_not": [
                {
                    "ids" : {
                       "values" : ["null","null"]
                    }
                  }
                ]
                ,
                "filter": [
                {          "query_string": {
                      "query": "( name.whitespace:*\\\\\\\\\\\\\\"te\\\\-s*) AND ( name.whitespace:*t\\\\\\\\\\\\\\"*)"
                    }
                }
          ,
            {
              "query_string": {
                "query": "testProperty.whitespace:*valueProperty*"
              }
           }
                ]
               }\s
             }\s
            }
           }
          ,"_source": false
          ,"fields": ["_id"]
          }
                """;
        when(elasticSearchClient.sendRequest(query, index)).thenReturn("{\"took\":39,\"timed_out\":false,\"_shards\":{\"total\":5,\"successful\":5,\"skipped\":0,\"failed\":0},\"hits\":{\"total\":{\"value\":1,\"relation\":\"eq\"},\"max_score\":null,\"hits\":[{\"_index\":\"profile_v2\",\"_type\":\"_doc\",\"_id\":\"6\",\"_score\":null,\"fields\":{\"userName\":[\"test\"]},\"sort\":[\"test\"]}]}}");
        COMMONS_UTILS.when(() -> CommonsUtils.getService(Mockito.any())).thenReturn(identityManager);
        long offset = 0;
        long limit = 10;
        List<String>  result = profileSearchConnector.search(null, filter, null, offset, limit);
        Assert.assertEquals(1, result.size());
    }
    @Test
    public void testSearchWithProfileSettingWithSpacedValue() throws InvocationTargetException, NoSuchMethodException, IllegalAccessException {
        ElasticSearchingClient elasticSearchClient = Mockito.mock(ElasticSearchingClient.class);
        profileSearchConnector = new ProfileSearchConnector(getInitParams(), elasticSearchClient, profilePropertyService, userPermissionService);
        IdentityManagerImpl identityManager = Mockito.mock(IdentityManagerImpl.class);
        ProfileFilter filter = new ProfileFilter();
        Sorting sorting = new Sorting(Sorting.SortBy.DATE, Sorting.OrderBy.DESC);
        ProfilePropertySetting profilePropertySetting = mock(ProfilePropertySetting.class);
        lenient().when(profilePropertySetting.getPropertyName()).thenReturn("testProperty");
        registerSetting("testProperty", profilePropertySetting);
        Map <String,String> profileSettings = new HashMap<>();
        List<Identity> excludedIdentityList = new ArrayList<>();
        Identity identity1 = new Identity("test","test");
        Identity identity2 = new Identity("test2","test2");
        excludedIdentityList.add(identity1);
        excludedIdentityList.add(identity2);
        profileSettings.put("testProperty","value of test Property");
        filter.setSearchEmail(false);
        filter.setSearchUserName(false);
        filter.setName("\\\"te-s t\\\"");
        filter.setEnabled(true);
        filter.setConnected(true);
        filter.setSorting(sorting);
        filter.setUserType("external");
        filter.setEnrollmentStatus("noEnrollmentPossible");
        filter.setProfileSettings(profileSettings);
        filter.setExcludedIdentityList(excludedIdentityList);
        filter.setRemoteIds(Collections.singletonList("test"));
        String index = "profile_alias";
        String query = """
          {
             "from" : 0, "size" : 10,
             "sort": {"lastUpdatedDate": {"order": "DESC"}}
          ,
          "query" : {
                "constant_score" : {
                  "filter" : {
                    "bool" :{
                "must": [
                {
                  "bool": {
                    "should": [
                            {
                              "term": {
                                "external": true
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must": {
                                  "exists": {
                                    "field": "lastLoginTime"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must_not": {
                                  "exists": {
                                    "field": "enrollmentDate"
                                    }
                                  },
                                "must": {
                                  "exists": {
                                    "field": "lastLoginTime"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "terms" :{
                    "userName" : ["test"]
                  }\s
                }
                ]
                ,
                "must_not": [
                {
                    "ids" : {
                       "values" : ["null","null"]
                    }
                  }
                ]
                ,
                "filter": [
                {          "query_string": {
                      "query": "( name.whitespace:*\\\\\\\\\\\\\\"te\\\\-s*) AND ( name.whitespace:*t\\\\\\\\\\\\\\"*)"
                    }
                }
          ,
            {
              "query_string": {
                "query": " testProperty.whitespace:*value* AND  testProperty.whitespace:*of* AND  testProperty.whitespace:*test* AND  testProperty.whitespace:*Property*"
              }
           }
                ]
               }\s
             }\s
            }
           }
          ,"_source": false
          ,"fields": ["_id"]
          }
                """;
        when(elasticSearchClient.sendRequest(query, index)).thenReturn("{\"took\":39,\"timed_out\":false,\"_shards\":{\"total\":5,\"successful\":5,\"skipped\":0,\"failed\":0},\"hits\":{\"total\":{\"value\":1,\"relation\":\"eq\"},\"max_score\":null,\"hits\":[{\"_index\":\"profile_v2\",\"_type\":\"_doc\",\"_id\":\"6\",\"_score\":null,\"fields\":{\"userName\":[\"test\"]},\"sort\":[\"test\"]}]}}");
        COMMONS_UTILS.when(() -> CommonsUtils.getService(Mockito.any())).thenReturn(identityManager);
        long offset = 0;
        long limit = 10;
        List<String>  result = profileSearchConnector.search(null, filter, null, offset, limit);
        Assert.assertEquals(1, result.size());
    }

    @Test
    public void testSearchWithProfileSettingAndSpecialChars() throws InvocationTargetException, NoSuchMethodException, IllegalAccessException {
        ElasticSearchingClient elasticSearchClient = Mockito.mock(ElasticSearchingClient.class);
        profileSearchConnector = new ProfileSearchConnector(getInitParams(), elasticSearchClient, profilePropertyService, userPermissionService);
        IdentityManagerImpl identityManager = Mockito.mock(IdentityManagerImpl.class);
        ProfileFilter filter = new ProfileFilter();
        Sorting sorting = new Sorting(Sorting.SortBy.DATE, Sorting.OrderBy.DESC);
        ProfilePropertySetting profilePropertySetting = mock(ProfilePropertySetting.class);
        lenient().when(profilePropertySetting.getPropertyName()).thenReturn("testProperty");
        registerSetting("testProperty", profilePropertySetting);
        Map <String,String> profileSettings = new HashMap<>();
        List<Identity> excludedIdentityList = new ArrayList<>();
        Identity identity1 = new Identity("test","test");
        Identity identity2 = new Identity("test2","test2");
        excludedIdentityList.add(identity1);
        excludedIdentityList.add(identity2);
        profileSettings.put("testProperty","value+ -=&&||of><!(){} test[]^\"~*? Property:");
        filter.setSearchEmail(false);
        filter.setSearchUserName(false);
        filter.setName("\\\"te-s t\\\"");
        filter.setEnabled(true);
        filter.setConnected(true);
        filter.setSorting(sorting);
        filter.setUserType("external");
        filter.setEnrollmentStatus("noEnrollmentPossible");
        filter.setProfileSettings(profileSettings);
        filter.setExcludedIdentityList(excludedIdentityList);
        filter.setRemoteIds(Collections.singletonList("test"));
        String index = "profile_alias";
        String query = """
          {
             "from" : 0, "size" : 10,
             "sort": {"lastUpdatedDate": {"order": "DESC"}}
          ,
          "query" : {
                "constant_score" : {
                  "filter" : {
                    "bool" :{
                "must": [
                {
                  "bool": {
                    "should": [
                            {
                              "term": {
                                "external": true
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must": {
                                  "exists": {
                                    "field": "lastLoginTime"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must_not": {
                                  "exists": {
                                    "field": "enrollmentDate"
                                    }
                                  },
                                "must": {
                                  "exists": {
                                    "field": "lastLoginTime"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "terms" :{
                    "userName" : ["test"]
                  }\s
                }
                ]
                ,
                "must_not": [
                {
                    "ids" : {
                       "values" : ["null","null"]
                    }
                  }
                ]
                ,
                "filter": [
                {          "query_string": {
                      "query": "( name.whitespace:*\\\\\\\\\\\\\\"te\\\\-s*) AND ( name.whitespace:*t\\\\\\\\\\\\\\"*)"
                    }
                }
          ,
            {
              "query_string": {
                "query": " testProperty.whitespace:*value\\\\+* AND  testProperty.whitespace:*\\\\-\\\\=\\\\&\\\\&\\\\|\\\\|of\\\\>\\\\<\\\\!\\\\(\\\\)\\\\{\\\\}* AND  testProperty.whitespace:*test\\\\[\\\\]\\\\^\\\\\\"\\\\~\\\\*\\\\?* AND  testProperty.whitespace:*Property\\\\:*"
              }
           }
                ]
               }\s
             }\s
            }
           }
          ,"_source": false
          ,"fields": ["_id"]
          }
                """;
        when(elasticSearchClient.sendRequest(query, index)).thenReturn("{\"took\":39,\"timed_out\":false,\"_shards\":{\"total\":5,\"successful\":5,\"skipped\":0,\"failed\":0},\"hits\":{\"total\":{\"value\":1,\"relation\":\"eq\"},\"max_score\":null,\"hits\":[{\"_index\":\"profile_v2\",\"_type\":\"_doc\",\"_id\":\"6\",\"_score\":null,\"fields\":{\"userName\":[\"test\"]},\"sort\":[\"test\"]}]}}");
        COMMONS_UTILS.when(() -> CommonsUtils.getService(Mockito.any())).thenReturn(identityManager);
        long offset = 0;
        long limit = 10;
        List<String>  result = profileSearchConnector.search(null, filter, null, offset, limit);
        Assert.assertEquals(1, result.size());
    }

    @Test
    public void testSearchWithProfileSettingValueHoldingABackslash() {
        Assert.assertEquals("testProperty.whitespace:*a\\\\b*", getProfileSettingQueryString("a\\b"));
        Assert.assertEquals(" testProperty.whitespace:*R\\&D* AND  testProperty.whitespace:*'lead'* AND  testProperty.whitespace:*$1* AND  testProperty.whitespace:*\\\\* AND  testProperty.whitespace:*test*",
                            getProfileSettingQueryString("R&D 'lead' $1 \\ test"));
    }

    @Test
    public void testSearchWithProfileSettingValueHoldingASlash() {
        Assert.assertEquals("testProperty.whitespace:*a\\/b*", getProfileSettingQueryString("a/b"));
    }

    @Test
    public void testSearchWithProfileSettingValueHoldingDoubleQuotes() {
        Assert.assertEquals(" testProperty.whitespace:*say* AND  testProperty.whitespace:*\\\"hi\\\"*",
                            getProfileSettingQueryString("say \"hi\""));
    }

    @Test
    public void testSearchWithProfileSettingValueSplitOnWhitespace() {
        String expected = " testProperty.whitespace:*a* AND  testProperty.whitespace:*b*";
        Assert.assertEquals(expected, getProfileSettingQueryString("a\tb"));
        Assert.assertEquals(expected, getProfileSettingQueryString("a\r\nb"));
        Assert.assertEquals(expected, getProfileSettingQueryString("a\u3000b"));
    }

    @Test
    public void testSearchWithProfileSettingValueEscapedOnceAccentsRemoved() {
        Assert.assertEquals("testProperty.whitespace:*a\\=b*", getProfileSettingQueryString("a\u2260b"));
    }

    @Test
    public void testSearchWithABlankProfileSettingAfterAnotherOne() {
        Map<String, String> profileSettings = new LinkedHashMap<>();
        profileSettings.put("testProperty", "value");
        profileSettings.put("otherProperty", "  ");
        ProfilePropertySetting otherPropertySetting = mock(ProfilePropertySetting.class);
        registerSetting("otherProperty", otherPropertySetting);

        Assert.assertEquals("testProperty.whitespace:*value*", getProfileSettingQueryString(profileSettings));
    }

    @Test
    public void testSearchWithTwoProfileSettings() {
        Map<String, String> profileSettings = new LinkedHashMap<>();
        profileSettings.put("testProperty", "a");
        profileSettings.put("otherProperty", "b");
        ProfilePropertySetting otherPropertySetting = mock(ProfilePropertySetting.class);
        when(otherPropertySetting.getPropertyName()).thenReturn("otherProperty");
        registerSetting("otherProperty", otherPropertySetting);

        Assert.assertEquals(Arrays.asList("testProperty.whitespace:*a*", "otherProperty.whitespace:*b*"),
                            getProfileSettingQueryStrings(profileSettings));
    }

    /**
     * A criterion's name resolves to its setting whatever its case, so both
     * the one-word and the multi-word value search the field of the setting's
     * property name, never the name the caller sent
     */
    @Test
    public void testSearchWithAProfileSettingNameInAnotherCaseUsesThePropertyField() {
        Assert.assertEquals(Collections.singletonList(" testProperty.whitespace:*a* AND  testProperty.whitespace:*b*"),
                            getProfileSettingQueryStrings(Collections.singletonMap("TESTproperty", "a b")));
        Assert.assertEquals(Collections.singletonList("testProperty.whitespace:*a*"),
                            getProfileSettingQueryStrings(Collections.singletonMap("TESTproperty", "a")));
    }

    @Test
    public void testExactSearchWithProfileSettingValueHoldingReservedChars() {
        Assert.assertEquals(Collections.singletonList("testProperty.whitespace:a\\\\b"),
                            getProfileSettingQueryStrings(Collections.singletonMap("testProperty", "a\\b"), false));
        Assert.assertEquals(Collections.singletonList(" testProperty.whitespace:say AND  testProperty.whitespace:\\\"hi\\\""),
                            getProfileSettingQueryStrings(Collections.singletonMap("testProperty", "say \"hi\""), false));
    }

    @Test
    public void testSearchByNameHoldingReservedChars() {
        Assert.assertEquals("name.whitespace:*Jo\\\"hn*", getNameQueryString("Jo\"hn", false).path("query").asString());
        Assert.assertEquals("name.whitespace:*Jo\\\\hn*", getNameQueryString("Jo\\hn", false).path("query").asString());
        Assert.assertEquals("name.whitespace:*John\\/*", getNameQueryString("John/", false).path("query").asString());
        Assert.assertEquals("( name.whitespace:*Jo\\\"hn*) AND ( name.whitespace:*\\(Doe*)",
                            getNameQueryString("Jo\"hn (Doe", false).path("query").asString());
    }

    @Test
    public void testSearchByNameEmailAndUserNameHoldingReservedChars() {
        Assert.assertEquals("name.whitespace:*john\\+test@x.org* OR email:*john\\+test@x.org* OR userName:*john\\+test@x.org*",
                            getNameQueryString("john+test@x.org", true).path("query").asString());
    }

    @Test
    public void testSearchByNameSplitOnWhitespace() {
        JsonNode queryString = getNameQueryString("John\tDoe", false);
        Assert.assertEquals("( name.whitespace:*John*) AND ( name.whitespace:*Doe*)", queryString.path("query").asString());
        Assert.assertTrue(queryString.path("default_operator").isMissingNode());
    }

    @Test
    public void testSearchByQuotedBlankName() {
        Assert.assertEquals("name.whitespace:**", getNameQueryString("\"\t\"", false).path("query").asString());
    }

    @Test
    public void testSearchByQuotedNameKeepsTheAndOperator() {
        JsonNode queryString = getNameQueryString("\"John Doe\"", false);
        Assert.assertEquals("( name.whitespace:*John*) AND ( name.whitespace:*Doe*)", queryString.path("query").asString());
        Assert.assertEquals("AND", queryString.path("default_operator").asString());
    }

    @Test
    public void testSearchByGroupAndRemoteIdHoldingReservedChars() {
        ProfileFilter filter = new ProfileFilter();
        filter.setGroupIds(Collections.singletonList("/g\"x\\y"));
        filter.setMembershipType("member");
        filter.setRemoteIds(Collections.singletonList("jo\"hn\\"));
        JsonNode request = searchAndParse(filter);

        List<String> permissions = new ArrayList<>();
        request.findValues("permissions").forEach(values -> values.forEach(value -> permissions.add(value.asString())));
        Assert.assertTrue(permissions.toString(), permissions.contains("member:/g\"x\\y"));
        List<String> userNames = new ArrayList<>();
        request.findValues("userName").forEach(values -> values.forEach(value -> userNames.add(value.asString())));
        Assert.assertEquals(Collections.singletonList("jo\"hn\\"), userNames);
    }

    @Test
    public void testSearchWithProfileSettingNameHoldingReservedChars() {
        String propertyName = "my\"prop\\x";
        ProfilePropertySetting propertySetting = mock(ProfilePropertySetting.class);
        when(propertySetting.getPropertyName()).thenReturn(propertyName);
        registerSetting(propertyName, propertySetting);

        ProfileFilter filter = new ProfileFilter();
        filter.setProfileSettings(Collections.singletonMap(propertyName, "a"));
        Assert.assertEquals(Collections.singletonList("my\\\"prop\\\\x.whitespace:*a*"), getQueryStrings(searchAndParse(filter)));

        filter = new ProfileFilter();
        filter.setProfileSettings(Collections.singletonMap(propertyName, "a b"));
        Assert.assertEquals(Collections.singletonList(" my\\\"prop\\\\x.whitespace:*a* AND  my\\\"prop\\\\x.whitespace:*b*"),
                            getQueryStrings(searchAndParse(filter)));
    }

    @Test
    public void testSearchWithProfileSettingNameHoldingWhitespace() {
        String propertyName = "my\tprop";
        ProfilePropertySetting propertySetting = mock(ProfilePropertySetting.class);
        when(propertySetting.getPropertyName()).thenReturn(propertyName);
        registerSetting(propertyName, propertySetting);

        ProfileFilter filter = new ProfileFilter();
        filter.setProfileSettings(Collections.singletonMap(propertyName, "a"));
        Assert.assertEquals(Collections.singletonList("my\\\tprop.whitespace:*a*"), getQueryStrings(searchAndParse(filter)));

        filter = new ProfileFilter();
        filter.setProfileSettings(Collections.singletonMap(propertyName, "a b"));
        Assert.assertEquals(Collections.singletonList(" my\\\tprop.whitespace:*a* AND  my\\\tprop.whitespace:*b*"),
                            getQueryStrings(searchAndParse(filter)));
    }

    /**
     * The index stores a dotted property under its name with the dot replaced by
     * an underscore ({@link ProfileIndexingServiceConnector#getIndexedFieldName}):
     * a query on the raw name would match nothing.
     */
    @Test
    public void testSearchWithDottedProfileSettingNameQueriesTheIndexedField() {
        String propertyName = "phones.work";
        ProfilePropertySetting propertySetting = mock(ProfilePropertySetting.class);
        when(propertySetting.getPropertyName()).thenReturn(propertyName);
        registerSetting(propertyName, propertySetting);

        ProfileFilter filter = new ProfileFilter();
        filter.setProfileSettings(Collections.singletonMap(propertyName, "a"));
        Assert.assertEquals(Collections.singletonList("phones_work.whitespace:*a*"), getQueryStrings(searchAndParse(filter)));

        filter = new ProfileFilter();
        filter.setProfileSettings(Collections.singletonMap(propertyName, "a b"));
        Assert.assertEquals(Collections.singletonList(" phones_work.whitespace:*a* AND  phones_work.whitespace:*b*"),
                            getQueryStrings(searchAndParse(filter)));
    }

    /**
     * The filter of an administrator matches every address: the e-mail criterion
     * of the advanced filter and the e-mail branch of the name search name the
     * e-mail field alone, whatever the platform displays. The criterion is
     * recognised on the property the name resolves to, not on the name the
     * caller sent.
     */
    @Test
    public void testSearchByEmailMatchesEveryAddressForAdministrators() {
        mockEmailSetting(false);

        for (String key : List.of("email", "Email")) {
            Assert.assertEquals(Collections.singletonList("email:*a*"), getQueryStrings(searchAndParse(emailCriterion(key, "a", true))));
            Assert.assertEquals(Collections.singletonList(" email:*a* AND  email:*b*"),
                                getQueryStrings(searchAndParse(emailCriterion(key, "a b", true))));
        }
        Assert.assertEquals("name.whitespace:*a* OR email:*a*", getEmailNameQueryString("a", true, false));
        Assert.assertEquals("( name.whitespace:*a* OR email:*a*) AND ( name.whitespace:*b* OR email:*b*)",
                            getEmailNameQueryString("a b", true, false));
    }

    /**
     * The filter of any other viewer matches the addresses displayed to the
     * viewer only: the platform displays addresses (the e-mail property is
     * active and visible) and the index records that the owner did not hide
     * theirs.
     */
    @Test
    public void testSearchByEmailMatchesTheAddressesTheirOwnersShowForOtherViewers() {
        mockEmailSetting(true);

        for (String key : List.of("email", "Email")) {
            Assert.assertEquals(Collections.singletonList("(email:*a* AND emailShown:true)"),
                                getQueryStrings(searchAndParse(emailCriterion(key, "a", false))));
            Assert.assertEquals(Collections.singletonList(" (email:*a* AND emailShown:true) AND  (email:*b* AND emailShown:true)"),
                                getQueryStrings(searchAndParse(emailCriterion(key, "a b", false))));
        }
        Assert.assertEquals("name.whitespace:*a* OR (email:*a* AND emailShown:true)", getEmailNameQueryString("a", false, false));
        Assert.assertEquals("( name.whitespace:*a* OR (email:*a* AND emailShown:true)) AND ( name.whitespace:*b* OR (email:*b* AND emailShown:true))",
                            getEmailNameQueryString("a b", false, false));
        Assert.assertEquals("name.whitespace:*a* OR (email:*a* AND emailShown:true) OR userName:*a*",
                            getEmailNameQueryString("a", false, true));
        Assert.assertEquals(ProfileIndexingServiceConnector.EMAIL_SHOWN_FIELD, "emailShown");
    }

    /**
     * While the platform displays no address, because the e-mail property is
     * not active, not visible or missing, the filter of another viewer matches
     * none: the name search keeps its other branches, and the e-mail criterion
     * of the advanced filter matches no profile, which is not the same as
     * leaving the criterion out.
     */
    @Test
    public void testSearchByEmailMatchesNothingForOtherViewersWhilePlatformDisplaysNoAddress() {
        for (boolean[] displayed : new boolean[][] { { false, true }, { true, false }, { false, false } }) {
            mockEmailSetting(displayed[0], displayed[1]);
            assertEmailCriterionMatchesNothing(searchAndParse(emailCriterion("email", "a", false)));
            assertEmailCriterionMatchesNothing(searchAndParse(emailCriterion("email", "a b", false)));
            Assert.assertEquals("name.whitespace:*a*", getEmailNameQueryString("a", false, false));
            Assert.assertEquals("( name.whitespace:*a*) AND ( name.whitespace:*b*)", getEmailNameQueryString("a b", false, false));
        }

        // no e-mail property at all: the criterion names no known property, so
        // it is not applied, like any other unknown property, and no e-mail
        // clause is sent for the name search
        when(profilePropertyService.getProfileSettingByName("email")).thenReturn(null);
        registeredSettings.removeIf(setting -> "email".equals(setting.getPropertyName()));
        JsonNode request = searchAndParse(emailCriterion("email", "a", false));
        Assert.assertEquals(Collections.emptyList(), getQueryStrings(request));
        Assert.assertEquals(0, request.findValues("match_none").size());
        Assert.assertEquals("name.whitespace:*a*", getEmailNameQueryString("a", false, false));
    }

    @Test
    public void testSearchWithEmailProfileSettingKeepsTheOtherProfileSettings() {
        mockEmailSetting(false);
        ProfilePropertySetting otherSetting = mock(ProfilePropertySetting.class);
        registerSetting("otherProperty", otherSetting);

        Map<String, String> profileSettings = new LinkedHashMap<>();
        profileSettings.put("email", "a");
        profileSettings.put("otherProperty", "b");
        ProfileFilter filter = new ProfileFilter();
        filter.setProfileSettings(profileSettings);
        JsonNode request = searchAndParse(filter);
        Assert.assertEquals(Collections.singletonList("otherProperty.whitespace:*b*"), getQueryStrings(request));
        Assert.assertEquals(1, request.findValues("match_none").size());
    }

    private void mockEmailSetting(boolean displayed) {
        mockEmailSetting(displayed, displayed);
    }

    /**
     * Mocks the e-mail setting the platform holds. An administrator's filter
     * never reads it, so a test of that filter mocks it without stubbing what
     * the strict runner would then flag as unused.
     */
    private void mockEmailSetting(boolean active, boolean visible) {
        ProfilePropertySetting emailSetting = mock(ProfilePropertySetting.class);
        lenient().when(emailSetting.getPropertyName()).thenReturn("email");
        lenient().when(emailSetting.isActive()).thenReturn(active);
        lenient().when(emailSetting.isVisible()).thenReturn(visible);
        lenient().when(profilePropertyService.getProfileSettingByName("email")).thenReturn(emailSetting);
        lenient().when(profilePropertyService.getProfileSettingByName("Email")).thenReturn(emailSetting);
        // the criteria of the advanced filter are looked up in the list of the
        // settings
        registeredSettings.removeIf(setting -> "email".equals(setting.getPropertyName()));
        registeredSettings.add(emailSetting);
        lenient().when(profilePropertyService.getPropertySettings()).thenReturn(registeredSettings);
    }

    private ProfileFilter emailCriterion(String key, String value, boolean administrator) {
        ProfileFilter filter = new ProfileFilter();
        filter.setSearchHiddenEmail(administrator);
        filter.setProfileSettings(Collections.singletonMap(key, value));
        return filter;
    }

    private String getEmailNameQueryString(String name, boolean administrator, boolean searchUserName) {
        ProfileFilter filter = new ProfileFilter();
        filter.setName(name);
        filter.setSearchEmail(true);
        filter.setSearchHiddenEmail(administrator);
        filter.setSearchUserName(searchUserName);
        return getQueryStrings(searchAndParse(filter)).getFirst();
    }

    private void assertEmailCriterionMatchesNothing(JsonNode request) {
        Assert.assertEquals(Collections.emptyList(), getQueryStrings(request));
        Assert.assertEquals(1, request.findValues("match_none").size());
    }

    private List<String> getQueryStrings(JsonNode request) {
        return request.findValues("query_string").stream().map(queryString -> queryString.path("query").asString()).toList();
    }

    /**
     * Searches with the filter and returns the request sent to Elasticsearch,
     * parsed by a strict JSON parser, like Elasticsearch's: a request that is
     * not valid JSON, a trailing comma included, fails the test. How
     * query_string parses the query texts is not exercised by this suite.
     */
    private JsonNode searchAndParse(ProfileFilter filter) {
        ElasticSearchingClient elasticSearchClient = Mockito.mock(ElasticSearchingClient.class);
        profileSearchConnector = new ProfileSearchConnector(getInitParams(), elasticSearchClient, profilePropertyService, userPermissionService);
        when(elasticSearchClient.sendRequest(anyString(), anyString())).thenReturn("{\"hits\":{\"hits\":[]}}");
        profileSearchConnector.search(null, filter, null, 0, 10);

        ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
        verify(elasticSearchClient).sendRequest(query.capture(), anyString());
        try {
            return new ObjectMapper().readTree(query.getValue());
        } catch (JacksonException e) {
            throw new AssertionError("The query sent to Elasticsearch is not valid JSON: " + query.getValue(), e);
        }
    }

    private JsonNode getNameQueryString(String name, boolean searchEmailAndUserName) {
        ProfileFilter filter = new ProfileFilter();
        filter.setName(name);
        filter.setSearchEmail(searchEmailAndUserName);
        filter.setSearchHiddenEmail(searchEmailAndUserName);
        filter.setSearchUserName(searchEmailAndUserName);
        JsonNode request = searchAndParse(filter);
        return request.findValues("query_string")
                      .stream()
                      .filter(queryString -> queryString.path("query").asString().contains("name.whitespace:"))
                      .findFirst()
                      .orElseThrow(() -> new AssertionError("No query_string on the name in " + request));
    }

    private String getProfileSettingQueryString(String value) {
        return getProfileSettingQueryString(Collections.singletonMap("testProperty", value));
    }

    private String getProfileSettingQueryString(Map<String, String> profileSettings) {
        List<String> queryStrings = getProfileSettingQueryStrings(profileSettings);
        return queryStrings.stream()
                           .filter(queryString -> queryString.contains("testProperty.whitespace:"))
                           .findFirst()
                           .orElseThrow(() -> new AssertionError("No query_string on testProperty in " + queryStrings));
    }

    private List<String> getProfileSettingQueryStrings(Map<String, String> profileSettings) {
        return getProfileSettingQueryStrings(profileSettings, true);
    }

    private List<String> getProfileSettingQueryStrings(Map<String, String> profileSettings, boolean wildcardSearch) {
        ProfilePropertySetting profilePropertySetting = mock(ProfilePropertySetting.class);
        lenient().when(profilePropertySetting.getPropertyName()).thenReturn("testProperty");
        registerSetting("testProperty", profilePropertySetting);
        ProfileFilter filter = new ProfileFilter();
        filter.setProfileSettings(profileSettings);
        filter.setWildcardSearch(wildcardSearch);
        return getQueryStrings(searchAndParse(filter));
    }

    @Test
    public void testCount() throws InvocationTargetException, NoSuchMethodException, IllegalAccessException {
        ElasticSearchingClient elasticSearchClient = Mockito.mock(ElasticSearchingClient.class);
        profileSearchConnector = new ProfileSearchConnector(getInitParams(), elasticSearchClient, profilePropertyService, userPermissionService);
        ProfileFilter filter = new ProfileFilter();
        Sorting sorting = new Sorting(Sorting.SortBy.DATE, Sorting.OrderBy.DESC);
        Map <String,String> profileSettings = new HashMap<>();
        List<Identity> excludedIdentityList = new ArrayList<>();
        Identity identity1 = new Identity("test1","test1");
        Identity identity2 = new Identity("test2","test2");
        excludedIdentityList.add(identity1);
        excludedIdentityList.add(identity2);
        profileSettings.put("test","test");
        filter.setSearchEmail(false);
        filter.setSearchUserName(false);
        filter.setName("\\\"te-s t\\\"");
        filter.setEnabled(true);
        filter.setConnected(true);
        filter.setSorting(sorting);
        filter.setUserType("external");
        filter.setEnrollmentStatus("noEnrollmentPossible");
        filter.setProfileSettings(profileSettings);
        filter.setExcludedIdentityList(excludedIdentityList);
        filter.setRemoteIds(Collections.singletonList("test"));
        String index = "profile_alias";
        String query = """
          {
             "from" : 0, "size" : 1,
             "sort": {"lastUpdatedDate": {"order": "DESC"}}
          ,
          "query" : {
                "constant_score" : {
                  "filter" : {
                    "bool" :{
                "must": [
                {
                  "bool": {
                    "should": [
                            {
                              "term": {
                                "external": true
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must": {
                                  "exists": {
                                    "field": "lastLoginTime"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "bool": {
                    "should": [
                            {
                              "bool": {
                                "must_not": {
                                  "exists": {
                                    "field": "enrollmentDate"
                                    }
                                  },
                                "must": {
                                  "exists": {
                                    "field": "lastLoginTime"
                                  }
                                }
                              }
                            }          ],
                    "minimum_should_match" : 1
                  }
                },
                {
                  "terms" :{
                    "userName" : ["test"]
                  }\s
                }
                ]
                ,
                "must_not": [
                {
                    "ids" : {
                       "values" : ["null","null"]
                    }
                  }
                ]
                ,
                "filter": [
                {          "query_string": {
                      "query": "( name.whitespace:*\\\\\\\\\\\\\\"te\\\\-s*) AND ( name.whitespace:*t\\\\\\\\\\\\\\"*)"
                    }
                }
                ]
               }\s
             }\s
            }
           }
          ,"_source": false
          ,"fields": ["_id"]
          }
                """;
        when(elasticSearchClient.sendRequest(query, index)).thenReturn("{\"took\":39,\"timed_out\":false,\"_shards\":{\"total\":5,\"successful\":5,\"skipped\":0,\"failed\":0},\"hits\":{\"total\":{\"value\":1,\"relation\":\"eq\"},\"max_score\":null,\"hits\":[{\"_index\":\"profile_v2\",\"_type\":\"_doc\",\"_id\":\"6\",\"_score\":null,\"fields\":{\"userName\":[\"test\"]},\"sort\":[\"test\"]}]}}");


        int result = profileSearchConnector.count(null, filter, null);
        Assert.assertEquals(1, result);
    }

    @Test
    public void testSearchWithSpace() {
      ElasticSearchingClient elasticSearchClient = Mockito.mock(ElasticSearchingClient.class);
      when(userPermissionService.getMembershipTypes()).thenReturn(Arrays.asList("member", "redactor"));
      profileSearchConnector = new ProfileSearchConnector(getInitParams(), elasticSearchClient, profilePropertyService, userPermissionService);
      IdentityManagerImpl identityManager = Mockito.mock(IdentityManagerImpl.class);
      ProfileFilter filter = new ProfileFilter();
      filter.setSearchEmail(false);
      filter.setSearchUserName(false);
      filter.setName("\\\"aaa\\\"");
      filter.setEnabled(true);
      filter.setUserType("internal");
      filter.setGroupIds(Arrays.asList("/spaces/test"));
      filter.setEnrollmentStatus("noEnrollmentPossible");
      String index = "profile_alias";
      String expectedQuery = """
        {
           "from" : 0, "size" : 10,
           "sort": {"lastName.raw": {"order": "ASC"}}
        ,
        "query" : {
              "constant_score" : {
                "filter" : {
                  "bool" :{
              "must": [
              {
                "terms" :{
                  "permissions" : ["member:\\/spaces\\/test","redactor:\\/spaces\\/test"]
                }\s
              }
        ,
              {
                "bool": {
                  "should": [
                          {
                            "term": {
                              "external": false
                            }
                          },
                          {
                            "bool": {
                              "must_not": {
                                "exists": {
                                  "field": "external"
                                }
                              }
                            }
                          }          ],
                  "minimum_should_match" : 1
                }
              },
              {
                "bool": {
                  "should": [
                          {
                            "bool": {
                              "must_not": {
                                "exists": {
                                  "field": "enrollmentDate"
                                  }
                                },
                              "must": {
                                "exists": {
                                  "field": "lastLoginTime"
                                }
                              }
                            }
                          }          ],
                  "minimum_should_match" : 1
                }
              }      ]
              ,
              "filter": [
              {          "query_string": {
                    "query": "name.whitespace:*\\\\\\\\\\\\\\"aaa\\\\\\\\\\\\\\"*"
                  }
              }
              ]
             }\s
           }\s
          }
         }
        ,"_source": false
        ,"fields": ["_id"]
        }
              """;
      when(elasticSearchClient.sendRequest(expectedQuery,
                                           index)).thenReturn("{\"took\":39,\"timed_out\":false,\"_shards\":{\"total\":5,\"successful\":5,\"skipped\":0,\"failed\":0},\"hits\":{\"total\":{\"value\":1,\"relation\":\"eq\"},\"max_score\":null,\"hits\":[{\"_index\":\"profile_v2\",\"_type\":\"_doc\",\"_id\":\"6\",\"_score\":null,\"fields\":{\"userName\":[\"aaa\"]},\"sort\":[\"aaa\"]}]}}");
      COMMONS_UTILS.when(() -> CommonsUtils.getService(Mockito.any())).thenReturn(identityManager);
      long offset = 0;
      long limit = 10;
      List<String> result = profileSearchConnector.search(null, filter, null, offset, limit);
      Assert.assertEquals(1, result.size());
    }

    /**
     * The enrollment filters behind the Pending Users tabs are valid JSON
     * once written, parsed strictly, and name no user type: an external
     * account is enrolled, or not, like any other
     */
    @Test
    public void testEnrollmentFiltersAreStrictJsonAndIgnoreTheUserType() {
      ElasticSearchingClient elasticSearchClient = Mockito.mock(ElasticSearchingClient.class);
      profileSearchConnector = new ProfileSearchConnector(getInitParams(), elasticSearchClient, profilePropertyService, userPermissionService);
      when(elasticSearchClient.sendRequest(anyString(), anyString())).thenReturn("{\"hits\":{\"hits\":[]}}");
      Map<String, String> expectedClauses = new LinkedHashMap<>();
      expectedClauses.put("notEnrolled",
                          "{\"bool\":{\"must_not\":[{\"exists\":{\"field\":\"enrollmentDate\"}},{\"exists\":{\"field\":\"lastLoginTime\"}}]}}");
      expectedClauses.put("enrolled", "{\"bool\":{\"must\":{\"exists\":{\"field\":\"enrollmentDate\"}}}}");
      expectedClauses.put("noEnrollmentPossible",
                          "{\"bool\":{\"must_not\":{\"exists\":{\"field\":\"enrollmentDate\"}},\"must\":{\"exists\":{\"field\":\"lastLoginTime\"}}}}");
      for (Map.Entry<String, String> expected : expectedClauses.entrySet()) {
        ProfileFilter filter = new ProfileFilter();
        filter.setConnected(false);
        filter.setEnrollmentStatus(expected.getKey());
        profileSearchConnector.search(null, filter, null, 0, 10);

        ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
        verify(elasticSearchClient, Mockito.atLeastOnce()).sendRequest(query.capture(), anyString());
        JsonNode request;
        try {
          request = new ObjectMapper().readTree(query.getValue());
        } catch (JacksonException e) {
          throw new AssertionError(expected.getKey() + " writes an invalid request: " + query.getValue(), e);
        }
        String compact = request.toString();
        Assert.assertTrue(expected.getKey() + ": " + compact, compact.contains("{\"should\":[" + expected.getValue() + "],\"minimum_should_match\":1}"));
        Assert.assertFalse(expected.getKey() + ": " + compact, compact.contains("\"external\""));
        Mockito.clearInvocations(elasticSearchClient);
      }
    }

    private String buildAdvancedFilterQuery(ProfileFilter filter) throws NoSuchMethodException,
                                                                  InvocationTargetException,
                                                                  IllegalAccessException {
      Method method = profileSearchConnector.getClass().getDeclaredMethod("buildAdvancedFilterExpression", ProfileFilter.class);
      method.setAccessible(true);
      return (String) method.invoke(profileSearchConnector, filter);
    }
    
    /**
     * Registers a visible setting in the list the connector looks settings up
     * in.
     */
    private void registerSetting(String propertyName, ProfilePropertySetting propertySetting) {
        lenient().when(propertySetting.getPropertyName()).thenReturn(propertyName);
        lenient().when(propertySetting.isVisible()).thenReturn(true);
        registeredSettings.add(propertySetting);
        lenient().when(profilePropertyService.getPropertySettings()).thenReturn(registeredSettings);
    }

    private InitParams getInitParams() {
        InitParams params = new InitParams();
        PropertiesParam constructorParams = new PropertiesParam();
        constructorParams.setName("constructor.params");
        constructorParams.setProperty("searchType", "profile_alias");
        constructorParams.setProperty("displayName", "profile_alias");
        constructorParams.setProperty("index", "profile_alias");
        constructorParams.setProperty("type", "profile_alias");
        constructorParams.setProperty("searchFields", "name");
        params.addParam(constructorParams);
        return params;
    }
}
