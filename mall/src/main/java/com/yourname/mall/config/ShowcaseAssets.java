package com.yourname.mall.config;

import com.yourname.mall.module.knowledge.service.KnowledgeRanker;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Local, reproducible media and search examples. Called only inside the initial showcase transaction. */
@Component
@RequiredArgsConstructor
class ShowcaseAssets {
    private final JdbcTemplate db;

    void initialize() {
        for (int i=1;i<=72;i++) {
            var image=UUID.randomUUID().toString();
            db.update("INSERT INTO shop_image(id,user_id,mime,content) VALUES(?,?,'image/png',?)",image,-i,avatar(i));
            db.update("UPDATE `user` SET avatar=? WHERE id=?","/api/media/"+image,-i);
        }
        archiveSearch();
    }

    private static byte[] avatar(int n) {
        var image=new BufferedImage(80,80,BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();
        try (var buffer=new ByteArrayOutputStream()) {
            float hue=(n*0.618034f)%1;
            g.setColor(Color.getHSBColor(hue,0.19f,0.99f));
            g.fillRect(0,0,80,80);
            g.setColor(Color.getHSBColor(hue,0.61f,0.73f));
            g.fillOval(8,53,64,54);
            g.fillOval(19,13,42,42);
            g.setColor(Color.WHITE);
            g.fillOval(29,29,5,6);
            g.fillOval(46,29,5,6);
            g.drawArc(33,35,14,9,200,140);
            ImageIO.write(image,"png",buffer);
            return buffer.toByteArray();
        } catch (IOException e) { throw new UncheckedIOException(e); }
        finally { g.dispose(); }
    }

    // Normalized character histograms for this private example only. Not compatible with cloud embeddings.
    private static float[] histogram(String text) {
        float[] vector=new float[256];
        text.codePoints().filter(Character::isLetterOrDigit).forEach(c -> vector[c%vector.length]++);
        double sum=0;
        for (float v:vector) sum+=v*v;
        double norm=Math.sqrt(sum);
        if (norm>0) for (int i=0;i<vector.length;i++) vector[i]/=norm;
        return vector;
    }

    private void archiveSearch() {
        record Chunk(long base,long index,long doc,int seq,String filename,String text) {}
        var chunks=db.query("""
            SELECT b.id,i.id,d.id,c.seq,d.filename,c.content FROM knowledge_base b
            JOIN knowledge_document d ON d.base_id=b.id JOIN knowledge_chunk c ON c.document_id=d.id
            JOIN knowledge_index i ON i.base_id=b.id
            WHERE b.name='演示商城 · 体验指南' AND b.enabled=0 AND i.model='local-char-frequency-v1' ORDER BY c.seq
            """,(rs,n) -> new Chunk(rs.getLong(1),rs.getLong(2),rs.getLong(3),rs.getInt(4),rs.getString(5),rs.getString(6)));
        var first=chunks.get(0);
        String question="演示订单支持支付调用吗？";
        long start=System.nanoTime();
        var query=histogram(question);
        var ranker=new KnowledgeRanker(question,true,70);
        for (var chunk:chunks) {
            var vector=histogram(chunk.text());
            var bytes=ByteBuffer.allocate(vector.length*Float.BYTES);
            double score=0;
            for (int i=0;i<vector.length;i++) {
                bytes.putFloat(vector[i]);
                score+=vector[i]*query[i];
            }
            db.update("INSERT INTO knowledge_vector(index_id,document_id,seq,embedding) VALUES(?,?,?,?)",
                    chunk.index(),chunk.doc(),chunk.seq(),bytes.array());
            ranker.add(chunk.doc(),chunk.filename(),chunk.seq(),chunk.text(),score);
        }
        var hit=ranker.top(1).get(0);
        db.update("""
            INSERT INTO ai_rag_log(base_id,index_id,outcome,follow_up,hit_count,matches_text,min_score,elapsed_ms)
            VALUES(?,?,'HIT',0,1,?,0,?)
            """,first.base(),first.index(),"离线字频 + BM25 · #"+hit.documentId()+" / "+hit.seq()+" · "+hit.score(),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start));
        db.update("INSERT INTO ai_chat_session(user_id,session_key,title) VALUES(-2,?,'【离线示例】演示订单支付')",UUID.randomUUID().toString());
        long session=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        db.update("INSERT INTO ai_chat_message(session_id,role,content) VALUES(?,'user',?)",session,question);
        db.update("INSERT INTO ai_chat_message(session_id,role,content) VALUES(?,'assistant',?)",session,hit.content());
        db.update("INSERT INTO ai_chat_source(message_id,position_no,index_id,document_id,seq) VALUES(LAST_INSERT_ID(),1,?,?,?)",
                first.index(),hit.documentId(),hit.seq());
    }
}
