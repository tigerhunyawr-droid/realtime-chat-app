package com.taimoor.chat.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.taimoor.chat.model.Room;
import com.taimoor.chat.model.RoomType;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;

@DataJpaTest
class RoomRepositoryTest {

    @Autowired
    private RoomRepository rooms;
    @Autowired
    private TestEntityManager entityManager;

    @Test
    void searchByNameIsCaseInsensitive() {
        String marker = "Library" + UUID.randomUUID().toString().substring(0, 6);
        entityManager.persist(new Room("Study " + marker, null, RoomType.PUBLIC, "alice"));
        entityManager.persist(new Room("Random", null, RoomType.PUBLIC, "alice"));
        var page = rooms.searchByName(marker.toLowerCase(), PageRequest.of(0, 10));
        assertEquals(1, page.getTotalElements());
        assertTrue(page.getContent().get(0).getName().contains(marker));
    }

    @Test
    void findByTypeFiltersCorrectly() {
        entityManager.persist(new Room("Pub " + UUID.randomUUID().toString().substring(0, 6),
                null, RoomType.PUBLIC, "alice"));
        entityManager.persist(new Room("Priv " + UUID.randomUUID().toString().substring(0, 6),
                null, RoomType.PRIVATE, "alice"));
        var pub = rooms.findByType(RoomType.PUBLIC, PageRequest.of(0, 50));
        var priv = rooms.findByType(RoomType.PRIVATE, PageRequest.of(0, 50));
        assertTrue(pub.getContent().stream().allMatch(r -> r.getType() == RoomType.PUBLIC));
        assertTrue(priv.getContent().stream().allMatch(r -> r.getType() == RoomType.PRIVATE));
        assertTrue(priv.getTotalElements() >= 1);
    }
}
