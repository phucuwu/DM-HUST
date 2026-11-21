/**
 * Deliberately WRONG classes, test sources only. Each one breaks exactly one architecture rule, so
 * {@code ArchitectureRulesTest} can prove that every rule really fails on a violation and does not
 * pass vacuously (research R7). The package names mimic {@code vn.edu.hust.dmhust}; the package
 * lives outside it, so neither component scanning nor the production rule scan ever sees these
 * classes. Never copy anything from here.
 */
package vn.edu.hust.archfixture;
