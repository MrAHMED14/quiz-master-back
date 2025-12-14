package com.quiz.services;

import javax.jws.WebService;
import javax.jws.WebMethod;
import javax.jws.WebParam;
import java.sql.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

@WebService(serviceName = "QuizService")
public class QuizService {

    private static final String DB_URL = "jdbc:mysql://localhost:3306/quiz_system";
    private static final String DB_USER = "root";
    private static final String DB_PASSWORD = "";

    private Connection getConnection() throws SQLException {
        try {
            Class.forName("com.mysql.jdbc.Driver");
            return DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL Driver not found", e);
        }
    }

    @WebMethod(operationName = "generateQuiz")
    public String generateQuiz(
            @WebParam(name = "numberOfQuestions") int numberOfQuestions,
            @WebParam(name = "topic") String topic) {

        Connection conn = null;
        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            conn = getConnection();

            String sql;
            if (topic != null && !topic.isEmpty() && !topic.equalsIgnoreCase("All")) {
                sql = "SELECT q.question_id, q.question_text, q.topic, q.difficulty " +
                     "FROM questions q WHERE q.topic = ? ORDER BY RAND() LIMIT ?";
                pstmt = conn.prepareStatement(sql);
                pstmt.setString(1, topic);
                pstmt.setInt(2, numberOfQuestions);
            } else {
                sql = "SELECT q.question_id, q.question_text, q.topic, q.difficulty " +
                     "FROM questions q ORDER BY RAND() LIMIT ?";
                pstmt = conn.prepareStatement(sql);
                pstmt.setInt(1, numberOfQuestions);
            }

            rs = pstmt.executeQuery();

            JSONArray questions = new JSONArray();
            while (rs.next()) {
                JSONObject question = new JSONObject();
                question.put("questionId", rs.getInt("question_id"));
                question.put("questionText", rs.getString("question_text"));
                question.put("topic", rs.getString("topic"));
                question.put("difficulty", rs.getString("difficulty"));
                question.put("choices", getChoicesForQuestion(rs.getInt("question_id")));
                questions.put(question);
            }

            JSONObject result = new JSONObject();
            result.put("status", "success");
            result.put("questions", questions);
            result.put("totalQuestions", questions.length());

            return result.toString();

        } catch (Exception e) {
            return "{\"status\":\"error\",\"message\":\"" + e.getMessage() + "\"}";
        } finally {
            try {
                if (rs != null) rs.close();
                if (pstmt != null) pstmt.close();
                if (conn != null) conn.close();
            } catch (SQLException e) {}
        }
    }

    @WebMethod(operationName = "getAvailableTopics")
    public String getAvailableTopics() {
        Connection conn = null;
        Statement stmt = null;
        ResultSet rs = null;

        try {
            conn = getConnection();
            stmt = conn.createStatement();
            String sql = "SELECT DISTINCT topic FROM questions ORDER BY topic";
            rs = stmt.executeQuery(sql);

            JSONArray topics = new JSONArray();
            while (rs.next()) {
                topics.put(rs.getString("topic"));
            }

            JSONObject result = new JSONObject();
            result.put("status", "success");
            result.put("topics", topics);

            return result.toString();

        } catch (Exception e) {
            return "{\"status\":\"error\",\"message\":\"" + e.getMessage() + "\"}";
        } finally {
            try {
                if (rs != null) rs.close();
                if (stmt != null) stmt.close();
                if (conn != null) conn.close();
            } catch (SQLException e) {}
        }
    }

    private JSONArray getChoicesForQuestion(int questionId) throws SQLException {
        Connection conn = null;
        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            conn = getConnection();
            String sql = "SELECT choice_label, choice_text FROM choices WHERE question_id = ? ORDER BY choice_label";
            pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, questionId);
            rs = pstmt.executeQuery();

            JSONArray choices = new JSONArray();
            while (rs.next()) {
                JSONObject choice = new JSONObject();
                choice.put("label", rs.getString("choice_label"));
                choice.put("text", rs.getString("choice_text"));
                choices.put(choice);
            }

            return choices;

        } finally {
            if (rs != null) rs.close();
            if (pstmt != null) pstmt.close();
            if (conn != null) conn.close();
        }
    }
}