/**
 * Cross-cutting infrastructure shared by every module (E00).
 * <p>Each top-level package is one module of the modular monolith. Modules talk to each other through
 * services and Spring application events, never through another module's repositories.
 */
package com.dayora.common;
