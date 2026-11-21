/**
 * Housing use cases, one per process. Each checks the Housing Manager role first through {@link
 * vn.edu.hust.dmhust.modules.housing.application.HousingActor}, takes its row locks in the order
 * building, room type, room, and records one audit row per change (research R2, R4, R7).
 */
package vn.edu.hust.dmhust.modules.housing.application;
