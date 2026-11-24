/**
 * Business modules expose HTTP through {@code api} and publish Java interfaces through {@code
 * contract}. Application handlers depend on domain repository contracts; infrastructure implements
 * those contracts. Modules use other modules only through their published contracts.
 */
package vn.edu.hust.dmhust.modules;
