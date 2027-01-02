/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.maven.plugin.compiler.incremental;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Reads from where a class can be used. A class which becomes more visible has the same effect
 * as an added class: it may hide, or be in conflict with, a class used by another source file.
 */
final class ClassVisibility extends ClassVisitor {
    /**
     * Visibility of a class in increasing order. Those values are saved in the cache file.
     */
    private static final int PRIVATE = 0, PACKAGE = 1, PROTECTED = 2;

    /**
     * Visibility of a public class. This is also the value used when the visibility is unknown.
     */
    static final int PUBLIC = 3;

    /**
     * Internal name of the class.
     */
    private final String className;

    /**
     * Access flags of the class.
     */
    private int access;

    private ClassVisibility(final ClassReader reader) {
        super(Opcodes.ASM9);
        className = reader.getClassName();
        access = reader.getAccess();
    }

    /**
     * Invoked for each entry of the {@code InnerClasses} attribute. For a nested class,
     * this is the only place where the {@code private} and {@code protected} flags are stored.
     */
    @Override
    public void visitInnerClass(String name, String outerName, String innerName, int flags) {
        if (className.equals(name)) {
            access = flags;
        }
    }

    /**
     * Returns the visibility of the class in the given file.
     *
     * @param file the class file to read
     * @return the visibility of the class, where a greater value means more visible
     * @throws IOException if an error occurred while reading the file
     */
    static int of(final Path file) throws IOException {
        final ClassReader reader;
        try {
            reader = new ClassReader(Files.readAllBytes(file));
        } catch (IllegalArgumentException e) {
            return PUBLIC; // Version of the class file not yet supported by ASM.
        }
        final var visitor = new ClassVisibility(reader);
        reader.accept(visitor, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        if ((visitor.access & Opcodes.ACC_PUBLIC) != 0) {
            return PUBLIC;
        } else if ((visitor.access & Opcodes.ACC_PROTECTED) != 0) {
            return PROTECTED;
        } else if ((visitor.access & Opcodes.ACC_PRIVATE) != 0) {
            return PRIVATE;
        }
        return PACKAGE;
    }
}
