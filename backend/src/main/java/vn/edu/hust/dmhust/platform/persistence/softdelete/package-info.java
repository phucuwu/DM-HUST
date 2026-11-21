/**
 * Platform soft delete (DEC §4.8, research R8). Every query of a soft-deletable entity skips
 * deleted rows automatically: the filter below is active in every Hibernate session ({@code
 * autoEnabled}), including loads by id ({@code applyToLoadByKey}). {@link
 * vn.edu.hust.dmhust.platform.persistence.softdelete.SoftDeleteBypass} is the one explicit way to
 * read deleted rows.
 */
// TRACE: US-S1-F01-004 AC-S1-F01-004-01
@FilterDef(
    name = SoftDeletableEntity.FILTER,
    defaultCondition = "is_deleted = false",
    autoEnabled = true,
    applyToLoadByKey = true)
package vn.edu.hust.dmhust.platform.persistence.softdelete;

import org.hibernate.annotations.FilterDef;
