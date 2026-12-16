/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.activemq.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import org.apache.activemq.transport.nio.NIOTransportFactory;
import org.apache.activemq.transport.tcp.SslTransportFactory;
import org.apache.activemq.transport.tcp.TcpTransportFactory;
import org.junit.Test;

public class FactoryFinderTest {

    private static final String TRANSPORT_FACTORY_PATH = "META-INF/services/org/apache/activemq/transport/";
    private static final String WIREFORMAT_FACTORY_PATH = "META-INF/services/org/apache/activemq/wireformat/";

    // Test path traversal attempts will throw an error
    @Test
    public void testPathTraversal() throws Exception {
        FactoryFinder finder = new FactoryFinder(TRANSPORT_FACTORY_PATH);

        try {
            finder.newInstance("../../tcp");
            fail("should have failed instantiation");
        } catch (InstantiationException e) {
            assertEquals("Provided key may not contain path separators",
                    e.getMessage());
        }
    }

    // Test path traversal attempts will throw an error
    @Test
    public void testPathTraversal2() throws Exception {
        FactoryFinder finder = new FactoryFinder(TRANSPORT_FACTORY_PATH);

        try {
            finder.newInstance("..");
            fail("should have failed instantiation");
        } catch (InstantiationException e) {
            assertEquals("Provided key escapes the FactoryFinder configured directory",
                    e.getMessage());
        }
    }

    @Test
    public void testPathTraversal3() throws Exception {
        FactoryFinder finder = new FactoryFinder(TRANSPORT_FACTORY_PATH);

        // test backslashes as well
        try {
            finder.newInstance("..\\..\\tcp");
            fail("should have failed instantiation");
        } catch (InstantiationException e) {
            assertEquals("Provided key may not contain path separators",
                    e.getMessage());
        }
    }

    // A key escaping into a sibling directory must not load a class of
    // another type (e.g. a TransportFactory from the wireformat finder)
    @Test
    public void testPathTraversalSiblingDirectory() throws Exception {
        FactoryFinder finder = new FactoryFinder(WIREFORMAT_FACTORY_PATH);

        try {
            finder.newInstance("../transport/tcp");
            fail("should have failed instantiation");
        } catch (InstantiationException e) {
            assertEquals("Provided key may not contain path separators",
                    e.getMessage());
        }
    }

    // Test that valid keys still resolve and load
    @Test
    public void testValidKeys() throws Exception {
        FactoryFinder finder = new FactoryFinder(TRANSPORT_FACTORY_PATH);
        assertTrue(finder.newInstance("tcp") instanceof TcpTransportFactory);
        assertTrue(finder.newInstance("ssl") instanceof SslTransportFactory);
        assertTrue(finder.newInstance("nio") instanceof NIOTransportFactory);
        // should not contain backslashes, even on Windows
        assertFalse(finder.resolvePath("tcp").contains("\\"));
        assertEquals(TRANSPORT_FACTORY_PATH + "tcp", finder.resolvePath("tcp"));

        try {
            // abc is a valid key but we should not be able to find it
            finder.newInstance("abc");
            fail("should have failed instantiation");
        } catch (IOException e) {
            assertTrue(e.getMessage().contains("Could not find factory class for resource"));
        }
    }

    @Test
    public void testBackslashReplace() throws Exception {
        // Forward slashes are usually used but this test uses backslashes to
        // test that resolvePath() will replace any backslashes
        String backslashPath = TRANSPORT_FACTORY_PATH.replace("/", "\\");
        FactoryFinder finder = new FactoryFinder(backslashPath);
        assertNotNull(finder.newInstance("tcp"));
        // should not contain backslashes
        assertFalse(finder.resolvePath("tcp").contains("\\"));
    }

}
