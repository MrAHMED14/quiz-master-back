package com.quiz.services;

import javax.jws.WebService;
import javax.jws.WebMethod;
import javax.jws.WebParam;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

@WebService(serviceName = "QuestionService")
public class QuestionService {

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

    // ==================== CREATE ====================
    @WebMethod(operationName = "addQuestion")
    public String addQuestion(
            @WebParam(name = "questionText") String questionText,
            @WebParam(name = "topic") String topic,
            @WebParam(name = "difficulty") String difficulty,
            @WebParam(name = "correctAnswer") String correctAnswer,
            @WebParam(name = "choicesJSON") String choicesJSON) {

        Connection conn = null;
        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            conn = getConnection();
            conn.setAutoCommit(false);

            // Insert question
            String sql = "INSERT INTO questions (question_text, topic, difficulty, correct_answer) VALUES (?, ?, ?, ?)";
            pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            pstmt.setString(1, questionText);
            pstmt.setString(2, topic);
            pstmt.setString(3, difficulty);
            pstmt.setString(4, correctAnswer);
            pstmt.executeUpdate();

            rs = pstmt.getGeneratedKeys();
            int questionId = 0;
            if (rs.next()) {
                questionId = rs.getInt(1);
            }

            // Insert choices
            JSONArray choices = new JSONArray(choicesJSON);
            String choiceSql = "INSERT INTO choices (question_id, choice_label, choice_text) VALUES (?, ?, ?)";
            PreparedStatement choiceStmt = conn.prepareStatement(choiceSql);

            for (int i = 0; i < choices.length(); i++) {
                JSONObject choice = choices.getJSONObject(i);
                choiceStmt.setInt(1, questionId);
                choiceStmt.setString(2, choice.getString("label"));
                choiceStmt.setString(3, choice.getString("text"));
                choiceStmt.addBatch();
            }
            choiceStmt.executeBatch();
            choiceStmt.close();

            conn.commit();

            JSONObject result = new JSONObject();
            result.put("status", "success");
            result.put("message", "Question added successfully");
            result.put("questionId", questionId);
            return result.toString();

        } catch (Exception e) {
            try {
                if (conn != null) conn.rollback();
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
            JSONObject error = new JSONObject();
            error.put("status", "error");
            error.put("message", e.getMessage());
            return error.toString();
        } finally {
            try {
                if (rs != null) rs.close();
                if (pstmt != null) pstmt.close();
                if (conn != null) conn.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    // ==================== READ ====================
    @WebMethod(operationName = "getAllQuestions")
    public String getAllQuestions() {
        Connection conn = null;
        Statement stmt = null;
        ResultSet rs = null;

        try {
            conn = getConnection();
            stmt = conn.createStatement();
            String sql = "SELECT question_id, question_text, topic, difficulty, correct_answer FROM questions";
            rs = stmt.executeQuery(sql);

            JSONArray questions = new JSONArray();
            while (rs.next()) {
                JSONObject question = new JSONObject();
                question.put("questionId", rs.getInt("question_id"));
                question.put("questionText", rs.getString("question_text"));
                question.put("topic", rs.getString("topic"));
                question.put("difficulty", rs.getString("difficulty"));
                question.put("correctAnswer", rs.getString("correct_answer"));
                question.put("choices", getChoicesForQuestion(rs.getInt("question_id")));
                questions.put(question);
            }

            JSONObject result = new JSONObject();
            result.put("status", "success");
            result.put("questions", questions);
            result.put("totalQuestions", questions.length());
            return result.toString();

        } catch (Exception e) {
            JSONObject error = new JSONObject();
            error.put("status", "error");
            error.put("message", e.getMessage());
            return error.toString();
        } finally {
            try {
                if (rs != null) rs.close();
                if (stmt != null) stmt.close();
                if (conn != null) conn.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    // ==================== UPDATE ====================
    @WebMethod(operationName = "updateQuestion")
    public String updateQuestion(
            @WebParam(name = "questionId") int questionId,
            @WebParam(name = "questionText") String questionText,
            @WebParam(name = "topic") String topic,
            @WebParam(name = "difficulty") String difficulty,
            @WebParam(name = "correctAnswer") String correctAnswer,
            @WebParam(name = "choicesJSON") String choicesJSON) {

        Connection conn = null;
        PreparedStatement pstmt = null;

        try {
            conn = getConnection();
            conn.setAutoCommit(false);

            // First, check if question exists
            String checkSql = "SELECT question_id FROM questions WHERE question_id = ?";
            pstmt = conn.prepareStatement(checkSql);
            pstmt.setInt(1, questionId);
            ResultSet rs = pstmt.executeQuery();

            if (!rs.next()) {
                JSONObject error = new JSONObject();
                error.put("status", "error");
                error.put("message", "Question not found with ID: " + questionId);
                return error.toString();
            }
            rs.close();
            pstmt.close();

            // Update question
            String updateSql = "UPDATE questions SET question_text = ?, topic = ?, " +
                              "difficulty = ?, correct_answer = ? WHERE question_id = ?";
            pstmt = conn.prepareStatement(updateSql);
            pstmt.setString(1, questionText);
            pstmt.setString(2, topic);
            pstmt.setString(3, difficulty);
            pstmt.setString(4, correctAnswer);
            pstmt.setInt(5, questionId);
            pstmt.executeUpdate();
            pstmt.close();

            // Delete old choices
            String deleteSql = "DELETE FROM choices WHERE question_id = ?";
            pstmt = conn.prepareStatement(deleteSql);
            pstmt.setInt(1, questionId);
            pstmt.executeUpdate();
            pstmt.close();

            // Insert new choices
            JSONArray choices = new JSONArray(choicesJSON);
            String choiceSql = "INSERT INTO choices (question_id, choice_label, choice_text) VALUES (?, ?, ?)";
            pstmt = conn.prepareStatement(choiceSql);

            for (int i = 0; i < choices.length(); i++) {
                JSONObject choice = choices.getJSONObject(i);
                pstmt.setInt(1, questionId);
                pstmt.setString(2, choice.getString("label"));
                pstmt.setString(3, choice.getString("text"));
                pstmt.addBatch();
            }
            pstmt.executeBatch();

            conn.commit();

            JSONObject result = new JSONObject();
            result.put("status", "success");
            result.put("message", "Question updated successfully");
            result.put("questionId", questionId);
            return result.toString();

        } catch (Exception e) {
            try {
                if (conn != null) conn.rollback();
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
            JSONObject error = new JSONObject();
            error.put("status", "error");
            error.put("message", e.getMessage());
            return error.toString();
        } finally {
            try {
                if (pstmt != null) pstmt.close();
                if (conn != null) conn.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    // ==================== DELETE ====================
    @WebMethod(operationName = "deleteQuestion")
    public String deleteQuestion(@WebParam(name = "questionId") int questionId) {
        Connection conn = null;
        PreparedStatement pstmt = null;

        try {
            conn = getConnection();
            conn.setAutoCommit(false);

            // Check if question exists
            String checkSql = "SELECT question_id FROM questions WHERE question_id = ?";
            pstmt = conn.prepareStatement(checkSql);
            pstmt.setInt(1, questionId);
            ResultSet rs = pstmt.executeQuery();

            if (!rs.next()) {
                JSONObject error = new JSONObject();
                error.put("status", "error");
                error.put("message", "Question not found with ID: " + questionId);
                return error.toString();
            }
            rs.close();
            pstmt.close();

            // Delete choices first (foreign key constraint)
            String deleteChoicesSql = "DELETE FROM choices WHERE question_id = ?";
            pstmt = conn.prepareStatement(deleteChoicesSql);
            pstmt.setInt(1, questionId);
            int choicesDeleted = pstmt.executeUpdate();
            pstmt.close();

            // Delete question
            String deleteQuestionSql = "DELETE FROM questions WHERE question_id = ?";
            pstmt = conn.prepareStatement(deleteQuestionSql);
            pstmt.setInt(1, questionId);
            int rowsAffected = pstmt.executeUpdate();

            conn.commit();

            JSONObject result = new JSONObject();
            result.put("status", "success");
            result.put("message", "Question deleted successfully");
            result.put("questionId", questionId);
            result.put("choicesDeleted", choicesDeleted);
            result.put("rowsAffected", rowsAffected);
            return result.toString();

        } catch (Exception e) {
            try {
                if (conn != null) conn.rollback();
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
            JSONObject error = new JSONObject();
            error.put("status", "error");
            error.put("message", e.getMessage());
            return error.toString();
        } finally {
            try {
                if (pstmt != null) pstmt.close();
                if (conn != null) conn.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    // ==================== HELPER METHOD ====================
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