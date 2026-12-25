package de.timompf.secretcontacts.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY name COLLATE NOCASE")
    fun all(): List<BookEntity>

    @Query("SELECT * FROM books WHERE id = :id")
    fun get(id: Long): BookEntity?

    @Insert
    fun insert(book: BookEntity): Long

    @Update
    fun update(book: BookEntity)

    @Query("UPDATE books SET syncToken = :token WHERE id = :id")
    fun setSyncToken(id: Long, token: String?)

    @Query("UPDATE books SET lastSync = :time, lastError = :error WHERE id = :id")
    fun setSyncResult(id: Long, time: Long, error: String?)

    @Query("UPDATE books SET visibleToOtherApps = :visible WHERE id = :id")
    fun setVisible(id: Long, visible: Boolean)

    @Query("UPDATE books SET defaultSim = :sim WHERE id = :id")
    fun setDefaultSim(id: Long, sim: String?)

    @Query("UPDATE books SET color = :color WHERE id = :id")
    fun setColor(id: Long, color: Int)

    @Query("DELETE FROM books WHERE id = :id")
    fun delete(id: Long)

    @Query("DELETE FROM books")
    fun deleteAll()
}

@Dao
interface ContactDao {
    @Query("SELECT id, bookId, displayName, sortKey, organization, searchText FROM contacts WHERE state != 'DELETED' ORDER BY sortKey")
    fun observeRows(): Flow<List<ContactRow>>

    @Query("SELECT * FROM contacts WHERE id = :id AND state != 'DELETED'")
    fun observe(id: Long): Flow<ContactEntity?>

    @Query("SELECT * FROM contacts WHERE id = :id")
    fun get(id: Long): ContactEntity?

    @Query("SELECT * FROM contacts WHERE bookId = :bookId AND state != 'SYNCED'")
    fun pending(bookId: Long): List<ContactEntity>

    @Query("SELECT * FROM contacts WHERE bookId = :bookId AND href IS NOT NULL")
    fun withHref(bookId: Long): List<ContactEntity>

    @Query("SELECT * FROM contacts WHERE bookId = :bookId AND href = :href LIMIT 1")
    fun byHref(bookId: Long, href: String): ContactEntity?

    @Query("SELECT * FROM contacts WHERE bookId = :bookId AND state != 'DELETED'")
    fun allOfBook(bookId: Long): List<ContactEntity>

    @Query("SELECT COUNT(*) FROM contacts WHERE state != 'SYNCED'")
    fun observePendingCount(): Flow<Int>

    @Insert
    fun insert(contact: ContactEntity): Long

    @Update
    fun update(contact: ContactEntity)

    @Query("UPDATE contacts SET href = :href, etag = :etag, state = 'SYNCED' WHERE id = :id AND vcard = :vcard AND state != 'DELETED'")
    fun markSynced(id: Long, href: String, etag: String?, vcard: String): Int

    @Query("UPDATE contacts SET href = :href, etag = :etag, state = CASE WHEN state = 'NEW' THEN 'DIRTY' ELSE state END WHERE id = :id")
    fun attachRemote(id: Long, href: String, etag: String?): Int

    @Query("UPDATE contacts SET state = 'DELETED' WHERE id = :id")
    fun markDeleted(id: Long)

    @Query("UPDATE contacts SET sim = :sim WHERE id = :id")
    fun setSim(id: Long, sim: String?)

    @Query("DELETE FROM contacts WHERE id = :id")
    fun delete(id: Long)

    @Insert
    fun insertPhones(phones: List<PhoneEntity>)

    @Query("DELETE FROM phones WHERE contactId = :contactId")
    fun deletePhones(contactId: Long)

    @Query(
        "SELECT p.matchKey AS matchKey, c.id AS contactId, c.displayName AS displayName, c.bookId AS bookId, c.sim AS sim " +
            "FROM phones p JOIN contacts c ON c.id = p.contactId WHERE p.matchKey = :key AND c.state != 'DELETED' LIMIT 1",
    )
    fun ownerOf(key: String): NumberOwner?

    @Query(
        "SELECT p.matchKey AS matchKey, c.id AS contactId, c.displayName AS displayName, c.bookId AS bookId, c.sim AS sim " +
            "FROM phones p JOIN contacts c ON c.id = p.contactId WHERE c.state != 'DELETED'",
    )
    fun observeOwners(): Flow<List<NumberOwner>>

    @Query(
        "SELECT c.id AS id, c.bookId AS bookId, c.uid AS uid, c.contentHash AS contentHash, b.visibleToOtherApps AS visible " +
            "FROM contacts c JOIN books b ON b.id = c.bookId WHERE c.state != 'DELETED'",
    )
    fun mirrorRows(): List<MirrorRow>
}
