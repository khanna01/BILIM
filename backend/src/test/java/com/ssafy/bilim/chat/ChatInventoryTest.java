package com.ssafy.bilim.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ssafy.bilim.chat.dto.ChatItem;
import com.ssafy.bilim.chat.mapper.ChatItemMapper;
import com.ssafy.bilim.chat.mapper.ChatItemMapper.PublicStatus;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class ChatInventoryTest {
    @Test
    void onlyPublicStatusesAppearAndOnlyAvailableItemsBecomeCards() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        var db = new JdbcTemplate(source);
        db.execute("""
                CREATE TABLE items(id BIGINT PRIMARY KEY, name VARCHAR, category_name VARCHAR,
                    description VARCHAR, status VARCHAR, available_from TIMESTAMP)
                """);
        db.update("""
                INSERT INTO items(id,name,status,available_from) VALUES
                    (1,'체스','AVAILABLE',NULL),(2,'우산','RENTED',NULL),
                    (3,'선풍기','REPAIR',CURRENT_TIMESTAMP),(4,'카메라','AVAILABLE',CURRENT_TIMESTAMP),
                    (5,'분실품','LOST',NULL),(6,'폐기품','DISPOSED',NULL)
                """);
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setMapperLocations(new ClassPathResource("mappers/ChatItemMapper.xml"));
        var mapper = new SqlSessionTemplate(factory.getObject()).getMapper(ChatItemMapper.class);
        var visible = List.of(new PublicStatus("카메라", "TIMED"), new PublicStatus("선풍기", "REPAIR"),
                new PublicStatus("우산", "RENTED"));
        assertEquals(visible, mapper.findOtherPublicItems(101));
        assertEquals(visible.subList(0, 2), mapper.findOtherPublicItems(2));
        assertEquals(List.of(1L), mapper.findRentable(50).stream().map(ChatItem::id).toList());
        assertEquals(List.of(), mapper.findRentableByIds(List.of(2L, 3L, 4L, 5L, 6L)));
    }
}
