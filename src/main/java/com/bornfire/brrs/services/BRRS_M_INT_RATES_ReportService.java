package com.bornfire.brrs.services;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.servlet.http.HttpServletRequest;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.ModelAndView;

import com.bornfire.brrs.entities.AuditServicesEntity;
import com.bornfire.brrs.entities.UserProfileRep;

@Service

public class BRRS_M_INT_RATES_ReportService {
	private static final Logger logger = LoggerFactory.getLogger(BRRS_M_INT_RATES_ReportService.class);

	@Autowired
	private Environment env;

	@Autowired
	AuditService auditService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	UserProfileRep userProfileRep;

	SimpleDateFormat dateformat = new SimpleDateFormat("dd-MMM-yyyy");

	// =========================================================
	// JDBC QUERY METHODS
	// =========================================================

//	public List<M_INT_RATES_Summary_Entity> getSummaryByDate(Date reportDate) {
//		return jdbcTemplate.query(
//			"SELECT * FROM BRRS_M_INT_RATES_SUMMARYTABLE WHERE REPORT_DATE = ?",
//			new Object[]{reportDate}, new M_INT_RATESSummaryRowMapper());
//	}

	public List<M_INT_RATES_Detail_Entity> getDetailByDate(Date reportDate) {
		return jdbcTemplate.query("SELECT * FROM BRRS_M_INT_RATES_DETAILTABLE WHERE REPORT_DATE = ?",
				new Object[] { reportDate }, new M_INT_RATESDetailRowMapper());
	}

	// Helper method to fetch existing live summary record with date truncation
	public List<M_INT_RATES_Summary_Entity> getSummaryByDate(Date reportDate) {
		String selectSql = "SELECT * FROM BRRS_M_INT_RATES_SUMMARYTABLE WHERE TRUNC(REPORT_DATE) = TRUNC(?)";
		return jdbcTemplate.query(selectSql, new BeanPropertyRowMapper<>(M_INT_RATES_Summary_Entity.class), reportDate);
	}

	// Helper method to fetch existing mod record if modifications exist
	public M_INT_RATES_Summary_Entity findMIntRatesModRecordByReportDate(Date reportDate) {
		String selectSql = "SELECT * FROM BRRS_M_INT_RATES_MOD_SUMMARYTABLE WHERE TRUNC(REPORT_DATE) = TRUNC(?)";
		List<M_INT_RATES_Summary_Entity> list = jdbcTemplate.query(selectSql,
				new BeanPropertyRowMapper<>(M_INT_RATES_Summary_Entity.class), reportDate);
		return list.isEmpty() ? null : list.get(0);
	}

	public List<M_INT_RATES_Archival_Summary_Entity> getArchivalSummaryByDateAndVersion(Date reportDate,
			BigDecimal version) {
		return jdbcTemplate.query(
				"SELECT * FROM BRRS_M_INT_RATES_ARCHIVALTABLE_SUMMARY WHERE REPORT_DATE = ? AND REPORT_VERSION = ?",
				new Object[] { reportDate, version }, new M_INT_RATESArchivalSummaryRowMapper());
	}

	public List<M_INT_RATES_Archival_Summary_Entity> getArchivalSummaryWithVersionAll() {
		return jdbcTemplate.query(
				"SELECT * FROM BRRS_M_INT_RATES_ARCHIVALTABLE_SUMMARY WHERE REPORT_VERSION IS NOT NULL ORDER BY REPORT_DATE ASC",
				new M_INT_RATESArchivalSummaryRowMapper());
	}

	public List<M_INT_RATES_Archival_Detail_Entity> getArchivalDetailByDateAndVersion(Date reportDate,
			BigDecimal version) {
		return jdbcTemplate.query(
				"SELECT * FROM BRRS_M_INT_RATES_ARCHIVALTABLE_DETAIL WHERE REPORT_DATE = ? AND REPORT_VERSION = ?",
				new Object[] { reportDate, version }, new M_INT_RATESArchivalDetailRowMapper());
	}

	public List<M_INT_RATES_RESUB_Summary_Entity> getResubSummaryByDateAndVersion(Date reportDate, BigDecimal version) {
		return jdbcTemplate.query(
				"SELECT * FROM BRRS_M_INT_RATES_RESUB_SUMMARYTABLE WHERE REPORT_DATE = ? AND REPORT_VERSION = ?",
				new Object[] { reportDate, version }, new M_INT_RATESResubSummaryRowMapper());
	}

	public List<M_INT_RATES_RESUB_Detail_Entity> getResubDetailByDateAndVersion(Date reportDate, BigDecimal version) {
		return jdbcTemplate.query(
				"SELECT * FROM BRRS_M_INT_RATES_RESUB_DETAILTABLE WHERE REPORT_DATE = ? AND REPORT_VERSION = ?",
				new Object[] { reportDate, version }, new M_INT_RATESResubDetailRowMapper());
	}

	public BigDecimal findMaxResubVersion(Date reportDate) {
		return jdbcTemplate.queryForObject(
				"SELECT MAX(REPORT_VERSION) FROM BRRS_M_INT_RATES_RESUB_SUMMARYTABLE WHERE REPORT_DATE = ?",
				new Object[] { reportDate }, BigDecimal.class);
	}

	// =========================================================
	// JDBC WRITE METHODS
	// =========================================================

	private static final String R_COLS = "R11_LENDING,R11_NOMINAL_INTEREST_RATE,R11_AVG_EFFECTIVE_RATE,R11_VOLUME,"
			+ "R12_LENDING,R12_NOMINAL_INTEREST_RATE,R12_AVG_EFFECTIVE_RATE,R12_VOLUME,"
			+ "R13_LENDING,R13_NOMINAL_INTEREST_RATE,R13_AVG_EFFECTIVE_RATE,R13_VOLUME,"
			+ "R14_LENDING,R14_NOMINAL_INTEREST_RATE,R14_AVG_EFFECTIVE_RATE,R14_VOLUME,"
			+ "R15_LENDING,R15_NOMINAL_INTEREST_RATE,R15_AVG_EFFECTIVE_RATE,R15_VOLUME,"
			+ "R16_LENDING,R16_NOMINAL_INTEREST_RATE,R16_AVG_EFFECTIVE_RATE,R16_VOLUME,"
			+ "R17_LENDING,R17_NOMINAL_INTEREST_RATE,R17_AVG_EFFECTIVE_RATE,R17_VOLUME,"
			+ "R18_LENDING,R18_NOMINAL_INTEREST_RATE,R18_AVG_EFFECTIVE_RATE,R18_VOLUME,"
			+ "R19_LENDING,R19_NOMINAL_INTEREST_RATE,R19_AVG_EFFECTIVE_RATE,R19_VOLUME,"
			+ "R20_LENDING,R20_NOMINAL_INTEREST_RATE,R20_AVG_EFFECTIVE_RATE,R20_VOLUME,"
			+ "R21_LENDING,R21_NOMINAL_INTEREST_RATE,R21_AVG_EFFECTIVE_RATE,R21_VOLUME,"
			+ "R22_LENDING,R22_NOMINAL_INTEREST_RATE,R22_AVG_EFFECTIVE_RATE,R22_VOLUME,"
			+ "R23_LENDING,R23_NOMINAL_INTEREST_RATE,R23_AVG_EFFECTIVE_RATE,R23_VOLUME,"
			+ "R24_LENDING,R24_NOMINAL_INTEREST_RATE,R24_AVG_EFFECTIVE_RATE,R24_VOLUME,"
			+ "R25_LENDING,R25_NOMINAL_INTEREST_RATE,R25_AVG_EFFECTIVE_RATE,R25_VOLUME,"
			+ "R26_LENDING,R26_NOMINAL_INTEREST_RATE,R26_AVG_EFFECTIVE_RATE,R26_VOLUME,"
			+ "R27_LENDING,R27_NOMINAL_INTEREST_RATE,R27_AVG_EFFECTIVE_RATE,R27_VOLUME,"
			+ "R28_LENDING,R28_NOMINAL_INTEREST_RATE,R28_AVG_EFFECTIVE_RATE,R28_VOLUME,"
			+ "R29_LENDING,R29_NOMINAL_INTEREST_RATE,R29_AVG_EFFECTIVE_RATE,R29_VOLUME,"
			+ "R30_LENDING,R30_NOMINAL_INTEREST_RATE,R30_AVG_EFFECTIVE_RATE,R30_VOLUME,"
			+ "R31_LENDING,R31_NOMINAL_INTEREST_RATE,R31_AVG_EFFECTIVE_RATE,R31_VOLUME,"
			+ "R32_LENDING,R32_NOMINAL_INTEREST_RATE,R32_AVG_EFFECTIVE_RATE,R32_VOLUME,"
			+ "R33_LENDING,R33_NOMINAL_INTEREST_RATE,R33_AVG_EFFECTIVE_RATE,R33_VOLUME,"
			+ "R34_LENDING,R34_NOMINAL_INTEREST_RATE,R34_AVG_EFFECTIVE_RATE,R34_VOLUME,"
			+ "R35_LENDING,R35_NOMINAL_INTEREST_RATE,R35_AVG_EFFECTIVE_RATE,R35_VOLUME,"
			+ "R36_LENDING,R36_NOMINAL_INTEREST_RATE,R36_AVG_EFFECTIVE_RATE,R36_VOLUME,"
			+ "R37_LENDING,R37_NOMINAL_INTEREST_RATE,R37_AVG_EFFECTIVE_RATE,R37_VOLUME,"
			+ "R38_LENDING,R38_NOMINAL_INTEREST_RATE,R38_AVG_EFFECTIVE_RATE,R38_VOLUME,"
			+ "R39_LENDING,R39_NOMINAL_INTEREST_RATE,R39_AVG_EFFECTIVE_RATE,R39_VOLUME,"
			+ "R40_LENDING,R40_NOMINAL_INTEREST_RATE,R40_AVG_EFFECTIVE_RATE,R40_VOLUME,"
			+ "R41_LENDING,R41_NOMINAL_INTEREST_RATE,R41_AVG_EFFECTIVE_RATE,R41_VOLUME,"
			+ "R42_LENDING,R42_NOMINAL_INTEREST_RATE,R42_AVG_EFFECTIVE_RATE,R42_VOLUME";

	private static final String R_FIELDS_SET = "R11_LENDING=?,R11_NOMINAL_INTEREST_RATE=?,R11_AVG_EFFECTIVE_RATE=?,R11_VOLUME=?,"
			+ "R12_LENDING=?,R12_NOMINAL_INTEREST_RATE=?,R12_AVG_EFFECTIVE_RATE=?,R12_VOLUME=?,"
			+ "R13_LENDING=?,R13_NOMINAL_INTEREST_RATE=?,R13_AVG_EFFECTIVE_RATE=?,R13_VOLUME=?,"
			+ "R14_LENDING=?,R14_NOMINAL_INTEREST_RATE=?,R14_AVG_EFFECTIVE_RATE=?,R14_VOLUME=?,"
			+ "R15_LENDING=?,R15_NOMINAL_INTEREST_RATE=?,R15_AVG_EFFECTIVE_RATE=?,R15_VOLUME=?,"
			+ "R16_LENDING=?,R16_NOMINAL_INTEREST_RATE=?,R16_AVG_EFFECTIVE_RATE=?,R16_VOLUME=?,"
			+ "R17_LENDING=?,R17_NOMINAL_INTEREST_RATE=?,R17_AVG_EFFECTIVE_RATE=?,R17_VOLUME=?,"
			+ "R18_LENDING=?,R18_NOMINAL_INTEREST_RATE=?,R18_AVG_EFFECTIVE_RATE=?,R18_VOLUME=?,"
			+ "R19_LENDING=?,R19_NOMINAL_INTEREST_RATE=?,R19_AVG_EFFECTIVE_RATE=?,R19_VOLUME=?,"
			+ "R20_LENDING=?,R20_NOMINAL_INTEREST_RATE=?,R20_AVG_EFFECTIVE_RATE=?,R20_VOLUME=?,"
			+ "R21_LENDING=?,R21_NOMINAL_INTEREST_RATE=?,R21_AVG_EFFECTIVE_RATE=?,R21_VOLUME=?,"
			+ "R22_LENDING=?,R22_NOMINAL_INTEREST_RATE=?,R22_AVG_EFFECTIVE_RATE=?,R22_VOLUME=?,"
			+ "R23_LENDING=?,R23_NOMINAL_INTEREST_RATE=?,R23_AVG_EFFECTIVE_RATE=?,R23_VOLUME=?,"
			+ "R24_LENDING=?,R24_NOMINAL_INTEREST_RATE=?,R24_AVG_EFFECTIVE_RATE=?,R24_VOLUME=?,"
			+ "R25_LENDING=?,R25_NOMINAL_INTEREST_RATE=?,R25_AVG_EFFECTIVE_RATE=?,R25_VOLUME=?,"
			+ "R26_LENDING=?,R26_NOMINAL_INTEREST_RATE=?,R26_AVG_EFFECTIVE_RATE=?,R26_VOLUME=?,"
			+ "R27_LENDING=?,R27_NOMINAL_INTEREST_RATE=?,R27_AVG_EFFECTIVE_RATE=?,R27_VOLUME=?,"
			+ "R28_LENDING=?,R28_NOMINAL_INTEREST_RATE=?,R28_AVG_EFFECTIVE_RATE=?,R28_VOLUME=?,"
			+ "R29_LENDING=?,R29_NOMINAL_INTEREST_RATE=?,R29_AVG_EFFECTIVE_RATE=?,R29_VOLUME=?,"
			+ "R30_LENDING=?,R30_NOMINAL_INTEREST_RATE=?,R30_AVG_EFFECTIVE_RATE=?,R30_VOLUME=?,"
			+ "R31_LENDING=?,R31_NOMINAL_INTEREST_RATE=?,R31_AVG_EFFECTIVE_RATE=?,R31_VOLUME=?,"
			+ "R32_LENDING=?,R32_NOMINAL_INTEREST_RATE=?,R32_AVG_EFFECTIVE_RATE=?,R32_VOLUME=?,"
			+ "R33_LENDING=?,R33_NOMINAL_INTEREST_RATE=?,R33_AVG_EFFECTIVE_RATE=?,R33_VOLUME=?,"
			+ "R34_LENDING=?,R34_NOMINAL_INTEREST_RATE=?,R34_AVG_EFFECTIVE_RATE=?,R34_VOLUME=?,"
			+ "R35_LENDING=?,R35_NOMINAL_INTEREST_RATE=?,R35_AVG_EFFECTIVE_RATE=?,R35_VOLUME=?,"
			+ "R36_LENDING=?,R36_NOMINAL_INTEREST_RATE=?,R36_AVG_EFFECTIVE_RATE=?,R36_VOLUME=?,"
			+ "R37_LENDING=?,R37_NOMINAL_INTEREST_RATE=?,R37_AVG_EFFECTIVE_RATE=?,R37_VOLUME=?,"
			+ "R38_LENDING=?,R38_NOMINAL_INTEREST_RATE=?,R38_AVG_EFFECTIVE_RATE=?,R38_VOLUME=?,"
			+ "R39_LENDING=?,R39_NOMINAL_INTEREST_RATE=?,R39_AVG_EFFECTIVE_RATE=?,R39_VOLUME=?,"
			+ "R40_LENDING=?,R40_NOMINAL_INTEREST_RATE=?,R40_AVG_EFFECTIVE_RATE=?,R40_VOLUME=?,"
			+ "R41_LENDING=?,R41_NOMINAL_INTEREST_RATE=?,R41_AVG_EFFECTIVE_RATE=?,R41_VOLUME=?,"
			+ "R42_LENDING=?,R42_NOMINAL_INTEREST_RATE=?,R42_AVG_EFFECTIVE_RATE=?,R42_VOLUME=?";

	private static final String R_PLACEHOLDERS = "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?,"
			+ "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?,"
			+ "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?,"
			+ "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?," + "?,?,?,?,"
			+ "?,?,?,?," + "?,?,?,?," + "?,?,?,?";

	private Object[] rFieldValues(M_INT_RATES_Summary_Entity e) {
		return new Object[] { e.getR11_LENDING(), e.getR11_NOMINAL_INTEREST_RATE(), e.getR11_AVG_EFFECTIVE_RATE(),
				e.getR11_VOLUME(), e.getR12_LENDING(), e.getR12_NOMINAL_INTEREST_RATE(), e.getR12_AVG_EFFECTIVE_RATE(),
				e.getR12_VOLUME(), e.getR13_LENDING(), e.getR13_NOMINAL_INTEREST_RATE(), e.getR13_AVG_EFFECTIVE_RATE(),
				e.getR13_VOLUME(), e.getR14_LENDING(), e.getR14_NOMINAL_INTEREST_RATE(), e.getR14_AVG_EFFECTIVE_RATE(),
				e.getR14_VOLUME(),

				e.getR15_LENDING(), e.getR15_NOMINAL_INTEREST_RATE(), e.getR15_AVG_EFFECTIVE_RATE(), e.getR15_VOLUME(),
				e.getR16_LENDING(), e.getR16_NOMINAL_INTEREST_RATE(), e.getR16_AVG_EFFECTIVE_RATE(), e.getR16_VOLUME(),
				e.getR17_LENDING(), e.getR17_NOMINAL_INTEREST_RATE(), e.getR17_AVG_EFFECTIVE_RATE(), e.getR17_VOLUME(),
				e.getR18_LENDING(), e.getR18_NOMINAL_INTEREST_RATE(), e.getR18_AVG_EFFECTIVE_RATE(), e.getR18_VOLUME(),

				e.getR19_LENDING(), e.getR19_NOMINAL_INTEREST_RATE(), e.getR19_AVG_EFFECTIVE_RATE(), e.getR19_VOLUME(),
				e.getR20_LENDING(), e.getR20_NOMINAL_INTEREST_RATE(), e.getR20_AVG_EFFECTIVE_RATE(), e.getR20_VOLUME(),
				e.getR21_LENDING(), e.getR21_NOMINAL_INTEREST_RATE(), e.getR21_AVG_EFFECTIVE_RATE(), e.getR21_VOLUME(),
				e.getR22_LENDING(), e.getR22_NOMINAL_INTEREST_RATE(), e.getR22_AVG_EFFECTIVE_RATE(), e.getR22_VOLUME(),

				e.getR23_LENDING(), e.getR23_NOMINAL_INTEREST_RATE(), e.getR23_AVG_EFFECTIVE_RATE(), e.getR23_VOLUME(),
				e.getR24_LENDING(), e.getR24_NOMINAL_INTEREST_RATE(), e.getR24_AVG_EFFECTIVE_RATE(), e.getR24_VOLUME(),
				e.getR25_LENDING(), e.getR25_NOMINAL_INTEREST_RATE(), e.getR25_AVG_EFFECTIVE_RATE(), e.getR25_VOLUME(),
				e.getR26_LENDING(), e.getR26_NOMINAL_INTEREST_RATE(), e.getR26_AVG_EFFECTIVE_RATE(), e.getR26_VOLUME(),

				e.getR27_LENDING(), e.getR27_NOMINAL_INTEREST_RATE(), e.getR27_AVG_EFFECTIVE_RATE(), e.getR27_VOLUME(),
				e.getR28_LENDING(), e.getR28_NOMINAL_INTEREST_RATE(), e.getR28_AVG_EFFECTIVE_RATE(), e.getR28_VOLUME(),
				e.getR29_LENDING(), e.getR29_NOMINAL_INTEREST_RATE(), e.getR29_AVG_EFFECTIVE_RATE(), e.getR29_VOLUME(),
				e.getR30_LENDING(), e.getR30_NOMINAL_INTEREST_RATE(), e.getR30_AVG_EFFECTIVE_RATE(), e.getR30_VOLUME(),

				e.getR31_LENDING(), e.getR31_NOMINAL_INTEREST_RATE(), e.getR31_AVG_EFFECTIVE_RATE(), e.getR31_VOLUME(),
				e.getR32_LENDING(), e.getR32_NOMINAL_INTEREST_RATE(), e.getR32_AVG_EFFECTIVE_RATE(), e.getR32_VOLUME(),
				e.getR33_LENDING(), e.getR33_NOMINAL_INTEREST_RATE(), e.getR33_AVG_EFFECTIVE_RATE(), e.getR33_VOLUME(),
				e.getR34_LENDING(), e.getR34_NOMINAL_INTEREST_RATE(), e.getR34_AVG_EFFECTIVE_RATE(), e.getR34_VOLUME(),

				e.getR35_LENDING(), e.getR35_NOMINAL_INTEREST_RATE(), e.getR35_AVG_EFFECTIVE_RATE(), e.getR35_VOLUME(),
				e.getR36_LENDING(), e.getR36_NOMINAL_INTEREST_RATE(), e.getR36_AVG_EFFECTIVE_RATE(), e.getR36_VOLUME(),
				e.getR37_LENDING(), e.getR37_NOMINAL_INTEREST_RATE(), e.getR37_AVG_EFFECTIVE_RATE(), e.getR37_VOLUME(),
				e.getR38_LENDING(), e.getR38_NOMINAL_INTEREST_RATE(), e.getR38_AVG_EFFECTIVE_RATE(), e.getR38_VOLUME(),

				e.getR39_LENDING(), e.getR39_NOMINAL_INTEREST_RATE(), e.getR39_AVG_EFFECTIVE_RATE(), e.getR39_VOLUME(),
				e.getR40_LENDING(), e.getR40_NOMINAL_INTEREST_RATE(), e.getR40_AVG_EFFECTIVE_RATE(), e.getR40_VOLUME(),
				e.getR41_LENDING(), e.getR41_NOMINAL_INTEREST_RATE(), e.getR41_AVG_EFFECTIVE_RATE(), e.getR41_VOLUME(),
				e.getR42_LENDING(), e.getR42_NOMINAL_INTEREST_RATE(), e.getR42_AVG_EFFECTIVE_RATE(),
				e.getR42_VOLUME() };
	}

	private Object[] rFieldValues(M_INT_RATES_Detail_Entity e) {
		return new Object[] { e.getR11_LENDING(), e.getR11_NOMINAL_INTEREST_RATE(), e.getR11_AVG_EFFECTIVE_RATE(),
				e.getR11_VOLUME(), e.getR12_LENDING(), e.getR12_NOMINAL_INTEREST_RATE(), e.getR12_AVG_EFFECTIVE_RATE(),
				e.getR12_VOLUME(), e.getR13_LENDING(), e.getR13_NOMINAL_INTEREST_RATE(), e.getR13_AVG_EFFECTIVE_RATE(),
				e.getR13_VOLUME(), e.getR14_LENDING(), e.getR14_NOMINAL_INTEREST_RATE(), e.getR14_AVG_EFFECTIVE_RATE(),
				e.getR14_VOLUME(),

				e.getR15_LENDING(), e.getR15_NOMINAL_INTEREST_RATE(), e.getR15_AVG_EFFECTIVE_RATE(), e.getR15_VOLUME(),
				e.getR16_LENDING(), e.getR16_NOMINAL_INTEREST_RATE(), e.getR16_AVG_EFFECTIVE_RATE(), e.getR16_VOLUME(),
				e.getR17_LENDING(), e.getR17_NOMINAL_INTEREST_RATE(), e.getR17_AVG_EFFECTIVE_RATE(), e.getR17_VOLUME(),
				e.getR18_LENDING(), e.getR18_NOMINAL_INTEREST_RATE(), e.getR18_AVG_EFFECTIVE_RATE(), e.getR18_VOLUME(),

				e.getR19_LENDING(), e.getR19_NOMINAL_INTEREST_RATE(), e.getR19_AVG_EFFECTIVE_RATE(), e.getR19_VOLUME(),
				e.getR20_LENDING(), e.getR20_NOMINAL_INTEREST_RATE(), e.getR20_AVG_EFFECTIVE_RATE(), e.getR20_VOLUME(),
				e.getR21_LENDING(), e.getR21_NOMINAL_INTEREST_RATE(), e.getR21_AVG_EFFECTIVE_RATE(), e.getR21_VOLUME(),
				e.getR22_LENDING(), e.getR22_NOMINAL_INTEREST_RATE(), e.getR22_AVG_EFFECTIVE_RATE(), e.getR22_VOLUME(),

				e.getR23_LENDING(), e.getR23_NOMINAL_INTEREST_RATE(), e.getR23_AVG_EFFECTIVE_RATE(), e.getR23_VOLUME(),
				e.getR24_LENDING(), e.getR24_NOMINAL_INTEREST_RATE(), e.getR24_AVG_EFFECTIVE_RATE(), e.getR24_VOLUME(),
				e.getR25_LENDING(), e.getR25_NOMINAL_INTEREST_RATE(), e.getR25_AVG_EFFECTIVE_RATE(), e.getR25_VOLUME(),
				e.getR26_LENDING(), e.getR26_NOMINAL_INTEREST_RATE(), e.getR26_AVG_EFFECTIVE_RATE(), e.getR26_VOLUME(),

				e.getR27_LENDING(), e.getR27_NOMINAL_INTEREST_RATE(), e.getR27_AVG_EFFECTIVE_RATE(), e.getR27_VOLUME(),
				e.getR28_LENDING(), e.getR28_NOMINAL_INTEREST_RATE(), e.getR28_AVG_EFFECTIVE_RATE(), e.getR28_VOLUME(),
				e.getR29_LENDING(), e.getR29_NOMINAL_INTEREST_RATE(), e.getR29_AVG_EFFECTIVE_RATE(), e.getR29_VOLUME(),
				e.getR30_LENDING(), e.getR30_NOMINAL_INTEREST_RATE(), e.getR30_AVG_EFFECTIVE_RATE(), e.getR30_VOLUME(),

				e.getR31_LENDING(), e.getR31_NOMINAL_INTEREST_RATE(), e.getR31_AVG_EFFECTIVE_RATE(), e.getR31_VOLUME(),
				e.getR32_LENDING(), e.getR32_NOMINAL_INTEREST_RATE(), e.getR32_AVG_EFFECTIVE_RATE(), e.getR32_VOLUME(),
				e.getR33_LENDING(), e.getR33_NOMINAL_INTEREST_RATE(), e.getR33_AVG_EFFECTIVE_RATE(), e.getR33_VOLUME(),
				e.getR34_LENDING(), e.getR34_NOMINAL_INTEREST_RATE(), e.getR34_AVG_EFFECTIVE_RATE(), e.getR34_VOLUME(),

				e.getR35_LENDING(), e.getR35_NOMINAL_INTEREST_RATE(), e.getR35_AVG_EFFECTIVE_RATE(), e.getR35_VOLUME(),
				e.getR36_LENDING(), e.getR36_NOMINAL_INTEREST_RATE(), e.getR36_AVG_EFFECTIVE_RATE(), e.getR36_VOLUME(),
				e.getR37_LENDING(), e.getR37_NOMINAL_INTEREST_RATE(), e.getR37_AVG_EFFECTIVE_RATE(), e.getR37_VOLUME(),
				e.getR38_LENDING(), e.getR38_NOMINAL_INTEREST_RATE(), e.getR38_AVG_EFFECTIVE_RATE(), e.getR38_VOLUME(),

				e.getR39_LENDING(), e.getR39_NOMINAL_INTEREST_RATE(), e.getR39_AVG_EFFECTIVE_RATE(), e.getR39_VOLUME(),
				e.getR40_LENDING(), e.getR40_NOMINAL_INTEREST_RATE(), e.getR40_AVG_EFFECTIVE_RATE(), e.getR40_VOLUME(),
				e.getR41_LENDING(), e.getR41_NOMINAL_INTEREST_RATE(), e.getR41_AVG_EFFECTIVE_RATE(), e.getR41_VOLUME(),
				e.getR42_LENDING(), e.getR42_NOMINAL_INTEREST_RATE(), e.getR42_AVG_EFFECTIVE_RATE(),
				e.getR42_VOLUME() };
	}

	private Object[] rFieldValues(M_INT_RATES_Archival_Summary_Entity e) {
		return new Object[] { e.getR11_LENDING(), e.getR11_NOMINAL_INTEREST_RATE(), e.getR11_AVG_EFFECTIVE_RATE(),
				e.getR11_VOLUME(), e.getR12_LENDING(), e.getR12_NOMINAL_INTEREST_RATE(), e.getR12_AVG_EFFECTIVE_RATE(),
				e.getR12_VOLUME(), e.getR13_LENDING(), e.getR13_NOMINAL_INTEREST_RATE(), e.getR13_AVG_EFFECTIVE_RATE(),
				e.getR13_VOLUME(), e.getR14_LENDING(), e.getR14_NOMINAL_INTEREST_RATE(), e.getR14_AVG_EFFECTIVE_RATE(),
				e.getR14_VOLUME(),

				e.getR15_LENDING(), e.getR15_NOMINAL_INTEREST_RATE(), e.getR15_AVG_EFFECTIVE_RATE(), e.getR15_VOLUME(),
				e.getR16_LENDING(), e.getR16_NOMINAL_INTEREST_RATE(), e.getR16_AVG_EFFECTIVE_RATE(), e.getR16_VOLUME(),
				e.getR17_LENDING(), e.getR17_NOMINAL_INTEREST_RATE(), e.getR17_AVG_EFFECTIVE_RATE(), e.getR17_VOLUME(),
				e.getR18_LENDING(), e.getR18_NOMINAL_INTEREST_RATE(), e.getR18_AVG_EFFECTIVE_RATE(), e.getR18_VOLUME(),

				e.getR19_LENDING(), e.getR19_NOMINAL_INTEREST_RATE(), e.getR19_AVG_EFFECTIVE_RATE(), e.getR19_VOLUME(),
				e.getR20_LENDING(), e.getR20_NOMINAL_INTEREST_RATE(), e.getR20_AVG_EFFECTIVE_RATE(), e.getR20_VOLUME(),
				e.getR21_LENDING(), e.getR21_NOMINAL_INTEREST_RATE(), e.getR21_AVG_EFFECTIVE_RATE(), e.getR21_VOLUME(),
				e.getR22_LENDING(), e.getR22_NOMINAL_INTEREST_RATE(), e.getR22_AVG_EFFECTIVE_RATE(), e.getR22_VOLUME(),

				e.getR23_LENDING(), e.getR23_NOMINAL_INTEREST_RATE(), e.getR23_AVG_EFFECTIVE_RATE(), e.getR23_VOLUME(),
				e.getR24_LENDING(), e.getR24_NOMINAL_INTEREST_RATE(), e.getR24_AVG_EFFECTIVE_RATE(), e.getR24_VOLUME(),
				e.getR25_LENDING(), e.getR25_NOMINAL_INTEREST_RATE(), e.getR25_AVG_EFFECTIVE_RATE(), e.getR25_VOLUME(),
				e.getR26_LENDING(), e.getR26_NOMINAL_INTEREST_RATE(), e.getR26_AVG_EFFECTIVE_RATE(), e.getR26_VOLUME(),

				e.getR27_LENDING(), e.getR27_NOMINAL_INTEREST_RATE(), e.getR27_AVG_EFFECTIVE_RATE(), e.getR27_VOLUME(),
				e.getR28_LENDING(), e.getR28_NOMINAL_INTEREST_RATE(), e.getR28_AVG_EFFECTIVE_RATE(), e.getR28_VOLUME(),
				e.getR29_LENDING(), e.getR29_NOMINAL_INTEREST_RATE(), e.getR29_AVG_EFFECTIVE_RATE(), e.getR29_VOLUME(),
				e.getR30_LENDING(), e.getR30_NOMINAL_INTEREST_RATE(), e.getR30_AVG_EFFECTIVE_RATE(), e.getR30_VOLUME(),

				e.getR31_LENDING(), e.getR31_NOMINAL_INTEREST_RATE(), e.getR31_AVG_EFFECTIVE_RATE(), e.getR31_VOLUME(),
				e.getR32_LENDING(), e.getR32_NOMINAL_INTEREST_RATE(), e.getR32_AVG_EFFECTIVE_RATE(), e.getR32_VOLUME(),
				e.getR33_LENDING(), e.getR33_NOMINAL_INTEREST_RATE(), e.getR33_AVG_EFFECTIVE_RATE(), e.getR33_VOLUME(),
				e.getR34_LENDING(), e.getR34_NOMINAL_INTEREST_RATE(), e.getR34_AVG_EFFECTIVE_RATE(), e.getR34_VOLUME(),

				e.getR35_LENDING(), e.getR35_NOMINAL_INTEREST_RATE(), e.getR35_AVG_EFFECTIVE_RATE(), e.getR35_VOLUME(),
				e.getR36_LENDING(), e.getR36_NOMINAL_INTEREST_RATE(), e.getR36_AVG_EFFECTIVE_RATE(), e.getR36_VOLUME(),
				e.getR37_LENDING(), e.getR37_NOMINAL_INTEREST_RATE(), e.getR37_AVG_EFFECTIVE_RATE(), e.getR37_VOLUME(),
				e.getR38_LENDING(), e.getR38_NOMINAL_INTEREST_RATE(), e.getR38_AVG_EFFECTIVE_RATE(), e.getR38_VOLUME(),

				e.getR39_LENDING(), e.getR39_NOMINAL_INTEREST_RATE(), e.getR39_AVG_EFFECTIVE_RATE(), e.getR39_VOLUME(),
				e.getR40_LENDING(), e.getR40_NOMINAL_INTEREST_RATE(), e.getR40_AVG_EFFECTIVE_RATE(), e.getR40_VOLUME(),
				e.getR41_LENDING(), e.getR41_NOMINAL_INTEREST_RATE(), e.getR41_AVG_EFFECTIVE_RATE(), e.getR41_VOLUME(),
				e.getR42_LENDING(), e.getR42_NOMINAL_INTEREST_RATE(), e.getR42_AVG_EFFECTIVE_RATE(),
				e.getR42_VOLUME() };
	}

	private Object[] rFieldValues(M_INT_RATES_Archival_Detail_Entity e) {
		return new Object[] { e.getR11_LENDING(), e.getR11_NOMINAL_INTEREST_RATE(), e.getR11_AVG_EFFECTIVE_RATE(),
				e.getR11_VOLUME(), e.getR12_LENDING(), e.getR12_NOMINAL_INTEREST_RATE(), e.getR12_AVG_EFFECTIVE_RATE(),
				e.getR12_VOLUME(), e.getR13_LENDING(), e.getR13_NOMINAL_INTEREST_RATE(), e.getR13_AVG_EFFECTIVE_RATE(),
				e.getR13_VOLUME(), e.getR14_LENDING(), e.getR14_NOMINAL_INTEREST_RATE(), e.getR14_AVG_EFFECTIVE_RATE(),
				e.getR14_VOLUME(),

				e.getR15_LENDING(), e.getR15_NOMINAL_INTEREST_RATE(), e.getR15_AVG_EFFECTIVE_RATE(), e.getR15_VOLUME(),
				e.getR16_LENDING(), e.getR16_NOMINAL_INTEREST_RATE(), e.getR16_AVG_EFFECTIVE_RATE(), e.getR16_VOLUME(),
				e.getR17_LENDING(), e.getR17_NOMINAL_INTEREST_RATE(), e.getR17_AVG_EFFECTIVE_RATE(), e.getR17_VOLUME(),
				e.getR18_LENDING(), e.getR18_NOMINAL_INTEREST_RATE(), e.getR18_AVG_EFFECTIVE_RATE(), e.getR18_VOLUME(),

				e.getR19_LENDING(), e.getR19_NOMINAL_INTEREST_RATE(), e.getR19_AVG_EFFECTIVE_RATE(), e.getR19_VOLUME(),
				e.getR20_LENDING(), e.getR20_NOMINAL_INTEREST_RATE(), e.getR20_AVG_EFFECTIVE_RATE(), e.getR20_VOLUME(),
				e.getR21_LENDING(), e.getR21_NOMINAL_INTEREST_RATE(), e.getR21_AVG_EFFECTIVE_RATE(), e.getR21_VOLUME(),
				e.getR22_LENDING(), e.getR22_NOMINAL_INTEREST_RATE(), e.getR22_AVG_EFFECTIVE_RATE(), e.getR22_VOLUME(),

				e.getR23_LENDING(), e.getR23_NOMINAL_INTEREST_RATE(), e.getR23_AVG_EFFECTIVE_RATE(), e.getR23_VOLUME(),
				e.getR24_LENDING(), e.getR24_NOMINAL_INTEREST_RATE(), e.getR24_AVG_EFFECTIVE_RATE(), e.getR24_VOLUME(),
				e.getR25_LENDING(), e.getR25_NOMINAL_INTEREST_RATE(), e.getR25_AVG_EFFECTIVE_RATE(), e.getR25_VOLUME(),
				e.getR26_LENDING(), e.getR26_NOMINAL_INTEREST_RATE(), e.getR26_AVG_EFFECTIVE_RATE(), e.getR26_VOLUME(),

				e.getR27_LENDING(), e.getR27_NOMINAL_INTEREST_RATE(), e.getR27_AVG_EFFECTIVE_RATE(), e.getR27_VOLUME(),
				e.getR28_LENDING(), e.getR28_NOMINAL_INTEREST_RATE(), e.getR28_AVG_EFFECTIVE_RATE(), e.getR28_VOLUME(),
				e.getR29_LENDING(), e.getR29_NOMINAL_INTEREST_RATE(), e.getR29_AVG_EFFECTIVE_RATE(), e.getR29_VOLUME(),
				e.getR30_LENDING(), e.getR30_NOMINAL_INTEREST_RATE(), e.getR30_AVG_EFFECTIVE_RATE(), e.getR30_VOLUME(),

				e.getR31_LENDING(), e.getR31_NOMINAL_INTEREST_RATE(), e.getR31_AVG_EFFECTIVE_RATE(), e.getR31_VOLUME(),
				e.getR32_LENDING(), e.getR32_NOMINAL_INTEREST_RATE(), e.getR32_AVG_EFFECTIVE_RATE(), e.getR32_VOLUME(),
				e.getR33_LENDING(), e.getR33_NOMINAL_INTEREST_RATE(), e.getR33_AVG_EFFECTIVE_RATE(), e.getR33_VOLUME(),
				e.getR34_LENDING(), e.getR34_NOMINAL_INTEREST_RATE(), e.getR34_AVG_EFFECTIVE_RATE(), e.getR34_VOLUME(),

				e.getR35_LENDING(), e.getR35_NOMINAL_INTEREST_RATE(), e.getR35_AVG_EFFECTIVE_RATE(), e.getR35_VOLUME(),
				e.getR36_LENDING(), e.getR36_NOMINAL_INTEREST_RATE(), e.getR36_AVG_EFFECTIVE_RATE(), e.getR36_VOLUME(),
				e.getR37_LENDING(), e.getR37_NOMINAL_INTEREST_RATE(), e.getR37_AVG_EFFECTIVE_RATE(), e.getR37_VOLUME(),
				e.getR38_LENDING(), e.getR38_NOMINAL_INTEREST_RATE(), e.getR38_AVG_EFFECTIVE_RATE(), e.getR38_VOLUME(),

				e.getR39_LENDING(), e.getR39_NOMINAL_INTEREST_RATE(), e.getR39_AVG_EFFECTIVE_RATE(), e.getR39_VOLUME(),
				e.getR40_LENDING(), e.getR40_NOMINAL_INTEREST_RATE(), e.getR40_AVG_EFFECTIVE_RATE(), e.getR40_VOLUME(),
				e.getR41_LENDING(), e.getR41_NOMINAL_INTEREST_RATE(), e.getR41_AVG_EFFECTIVE_RATE(), e.getR41_VOLUME(),
				e.getR42_LENDING(), e.getR42_NOMINAL_INTEREST_RATE(), e.getR42_AVG_EFFECTIVE_RATE(),
				e.getR42_VOLUME() };
	}

	private Object[] rFieldValues(M_INT_RATES_RESUB_Summary_Entity e) {
		return new Object[] { e.getR11_LENDING(), e.getR11_NOMINAL_INTEREST_RATE(), e.getR11_AVG_EFFECTIVE_RATE(),
				e.getR11_VOLUME(), e.getR12_LENDING(), e.getR12_NOMINAL_INTEREST_RATE(), e.getR12_AVG_EFFECTIVE_RATE(),
				e.getR12_VOLUME(), e.getR13_LENDING(), e.getR13_NOMINAL_INTEREST_RATE(), e.getR13_AVG_EFFECTIVE_RATE(),
				e.getR13_VOLUME(), e.getR14_LENDING(), e.getR14_NOMINAL_INTEREST_RATE(), e.getR14_AVG_EFFECTIVE_RATE(),
				e.getR14_VOLUME(),

				e.getR15_LENDING(), e.getR15_NOMINAL_INTEREST_RATE(), e.getR15_AVG_EFFECTIVE_RATE(), e.getR15_VOLUME(),
				e.getR16_LENDING(), e.getR16_NOMINAL_INTEREST_RATE(), e.getR16_AVG_EFFECTIVE_RATE(), e.getR16_VOLUME(),
				e.getR17_LENDING(), e.getR17_NOMINAL_INTEREST_RATE(), e.getR17_AVG_EFFECTIVE_RATE(), e.getR17_VOLUME(),
				e.getR18_LENDING(), e.getR18_NOMINAL_INTEREST_RATE(), e.getR18_AVG_EFFECTIVE_RATE(), e.getR18_VOLUME(),

				e.getR19_LENDING(), e.getR19_NOMINAL_INTEREST_RATE(), e.getR19_AVG_EFFECTIVE_RATE(), e.getR19_VOLUME(),
				e.getR20_LENDING(), e.getR20_NOMINAL_INTEREST_RATE(), e.getR20_AVG_EFFECTIVE_RATE(), e.getR20_VOLUME(),
				e.getR21_LENDING(), e.getR21_NOMINAL_INTEREST_RATE(), e.getR21_AVG_EFFECTIVE_RATE(), e.getR21_VOLUME(),
				e.getR22_LENDING(), e.getR22_NOMINAL_INTEREST_RATE(), e.getR22_AVG_EFFECTIVE_RATE(), e.getR22_VOLUME(),

				e.getR23_LENDING(), e.getR23_NOMINAL_INTEREST_RATE(), e.getR23_AVG_EFFECTIVE_RATE(), e.getR23_VOLUME(),
				e.getR24_LENDING(), e.getR24_NOMINAL_INTEREST_RATE(), e.getR24_AVG_EFFECTIVE_RATE(), e.getR24_VOLUME(),
				e.getR25_LENDING(), e.getR25_NOMINAL_INTEREST_RATE(), e.getR25_AVG_EFFECTIVE_RATE(), e.getR25_VOLUME(),
				e.getR26_LENDING(), e.getR26_NOMINAL_INTEREST_RATE(), e.getR26_AVG_EFFECTIVE_RATE(), e.getR26_VOLUME(),

				e.getR27_LENDING(), e.getR27_NOMINAL_INTEREST_RATE(), e.getR27_AVG_EFFECTIVE_RATE(), e.getR27_VOLUME(),
				e.getR28_LENDING(), e.getR28_NOMINAL_INTEREST_RATE(), e.getR28_AVG_EFFECTIVE_RATE(), e.getR28_VOLUME(),
				e.getR29_LENDING(), e.getR29_NOMINAL_INTEREST_RATE(), e.getR29_AVG_EFFECTIVE_RATE(), e.getR29_VOLUME(),
				e.getR30_LENDING(), e.getR30_NOMINAL_INTEREST_RATE(), e.getR30_AVG_EFFECTIVE_RATE(), e.getR30_VOLUME(),

				e.getR31_LENDING(), e.getR31_NOMINAL_INTEREST_RATE(), e.getR31_AVG_EFFECTIVE_RATE(), e.getR31_VOLUME(),
				e.getR32_LENDING(), e.getR32_NOMINAL_INTEREST_RATE(), e.getR32_AVG_EFFECTIVE_RATE(), e.getR32_VOLUME(),
				e.getR33_LENDING(), e.getR33_NOMINAL_INTEREST_RATE(), e.getR33_AVG_EFFECTIVE_RATE(), e.getR33_VOLUME(),
				e.getR34_LENDING(), e.getR34_NOMINAL_INTEREST_RATE(), e.getR34_AVG_EFFECTIVE_RATE(), e.getR34_VOLUME(),

				e.getR35_LENDING(), e.getR35_NOMINAL_INTEREST_RATE(), e.getR35_AVG_EFFECTIVE_RATE(), e.getR35_VOLUME(),
				e.getR36_LENDING(), e.getR36_NOMINAL_INTEREST_RATE(), e.getR36_AVG_EFFECTIVE_RATE(), e.getR36_VOLUME(),
				e.getR37_LENDING(), e.getR37_NOMINAL_INTEREST_RATE(), e.getR37_AVG_EFFECTIVE_RATE(), e.getR37_VOLUME(),
				e.getR38_LENDING(), e.getR38_NOMINAL_INTEREST_RATE(), e.getR38_AVG_EFFECTIVE_RATE(), e.getR38_VOLUME(),

				e.getR39_LENDING(), e.getR39_NOMINAL_INTEREST_RATE(), e.getR39_AVG_EFFECTIVE_RATE(), e.getR39_VOLUME(),
				e.getR40_LENDING(), e.getR40_NOMINAL_INTEREST_RATE(), e.getR40_AVG_EFFECTIVE_RATE(), e.getR40_VOLUME(),
				e.getR41_LENDING(), e.getR41_NOMINAL_INTEREST_RATE(), e.getR41_AVG_EFFECTIVE_RATE(), e.getR41_VOLUME(),
				e.getR42_LENDING(), e.getR42_NOMINAL_INTEREST_RATE(), e.getR42_AVG_EFFECTIVE_RATE(),
				e.getR42_VOLUME() };
	}

	private Object[] rFieldValues(M_INT_RATES_RESUB_Detail_Entity e) {
		return new Object[] { e.getR11_LENDING(), e.getR11_NOMINAL_INTEREST_RATE(), e.getR11_AVG_EFFECTIVE_RATE(),
				e.getR11_VOLUME(), e.getR12_LENDING(), e.getR12_NOMINAL_INTEREST_RATE(), e.getR12_AVG_EFFECTIVE_RATE(),
				e.getR12_VOLUME(), e.getR13_LENDING(), e.getR13_NOMINAL_INTEREST_RATE(), e.getR13_AVG_EFFECTIVE_RATE(),
				e.getR13_VOLUME(), e.getR14_LENDING(), e.getR14_NOMINAL_INTEREST_RATE(), e.getR14_AVG_EFFECTIVE_RATE(),
				e.getR14_VOLUME(),

				e.getR15_LENDING(), e.getR15_NOMINAL_INTEREST_RATE(), e.getR15_AVG_EFFECTIVE_RATE(), e.getR15_VOLUME(),
				e.getR16_LENDING(), e.getR16_NOMINAL_INTEREST_RATE(), e.getR16_AVG_EFFECTIVE_RATE(), e.getR16_VOLUME(),
				e.getR17_LENDING(), e.getR17_NOMINAL_INTEREST_RATE(), e.getR17_AVG_EFFECTIVE_RATE(), e.getR17_VOLUME(),
				e.getR18_LENDING(), e.getR18_NOMINAL_INTEREST_RATE(), e.getR18_AVG_EFFECTIVE_RATE(), e.getR18_VOLUME(),

				e.getR19_LENDING(), e.getR19_NOMINAL_INTEREST_RATE(), e.getR19_AVG_EFFECTIVE_RATE(), e.getR19_VOLUME(),
				e.getR20_LENDING(), e.getR20_NOMINAL_INTEREST_RATE(), e.getR20_AVG_EFFECTIVE_RATE(), e.getR20_VOLUME(),
				e.getR21_LENDING(), e.getR21_NOMINAL_INTEREST_RATE(), e.getR21_AVG_EFFECTIVE_RATE(), e.getR21_VOLUME(),
				e.getR22_LENDING(), e.getR22_NOMINAL_INTEREST_RATE(), e.getR22_AVG_EFFECTIVE_RATE(), e.getR22_VOLUME(),

				e.getR23_LENDING(), e.getR23_NOMINAL_INTEREST_RATE(), e.getR23_AVG_EFFECTIVE_RATE(), e.getR23_VOLUME(),
				e.getR24_LENDING(), e.getR24_NOMINAL_INTEREST_RATE(), e.getR24_AVG_EFFECTIVE_RATE(), e.getR24_VOLUME(),
				e.getR25_LENDING(), e.getR25_NOMINAL_INTEREST_RATE(), e.getR25_AVG_EFFECTIVE_RATE(), e.getR25_VOLUME(),
				e.getR26_LENDING(), e.getR26_NOMINAL_INTEREST_RATE(), e.getR26_AVG_EFFECTIVE_RATE(), e.getR26_VOLUME(),

				e.getR27_LENDING(), e.getR27_NOMINAL_INTEREST_RATE(), e.getR27_AVG_EFFECTIVE_RATE(), e.getR27_VOLUME(),
				e.getR28_LENDING(), e.getR28_NOMINAL_INTEREST_RATE(), e.getR28_AVG_EFFECTIVE_RATE(), e.getR28_VOLUME(),
				e.getR29_LENDING(), e.getR29_NOMINAL_INTEREST_RATE(), e.getR29_AVG_EFFECTIVE_RATE(), e.getR29_VOLUME(),
				e.getR30_LENDING(), e.getR30_NOMINAL_INTEREST_RATE(), e.getR30_AVG_EFFECTIVE_RATE(), e.getR30_VOLUME(),

				e.getR31_LENDING(), e.getR31_NOMINAL_INTEREST_RATE(), e.getR31_AVG_EFFECTIVE_RATE(), e.getR31_VOLUME(),
				e.getR32_LENDING(), e.getR32_NOMINAL_INTEREST_RATE(), e.getR32_AVG_EFFECTIVE_RATE(), e.getR32_VOLUME(),
				e.getR33_LENDING(), e.getR33_NOMINAL_INTEREST_RATE(), e.getR33_AVG_EFFECTIVE_RATE(), e.getR33_VOLUME(),
				e.getR34_LENDING(), e.getR34_NOMINAL_INTEREST_RATE(), e.getR34_AVG_EFFECTIVE_RATE(), e.getR34_VOLUME(),

				e.getR35_LENDING(), e.getR35_NOMINAL_INTEREST_RATE(), e.getR35_AVG_EFFECTIVE_RATE(), e.getR35_VOLUME(),
				e.getR36_LENDING(), e.getR36_NOMINAL_INTEREST_RATE(), e.getR36_AVG_EFFECTIVE_RATE(), e.getR36_VOLUME(),
				e.getR37_LENDING(), e.getR37_NOMINAL_INTEREST_RATE(), e.getR37_AVG_EFFECTIVE_RATE(), e.getR37_VOLUME(),
				e.getR38_LENDING(), e.getR38_NOMINAL_INTEREST_RATE(), e.getR38_AVG_EFFECTIVE_RATE(), e.getR38_VOLUME(),

				e.getR39_LENDING(), e.getR39_NOMINAL_INTEREST_RATE(), e.getR39_AVG_EFFECTIVE_RATE(), e.getR39_VOLUME(),
				e.getR40_LENDING(), e.getR40_NOMINAL_INTEREST_RATE(), e.getR40_AVG_EFFECTIVE_RATE(), e.getR40_VOLUME(),
				e.getR41_LENDING(), e.getR41_NOMINAL_INTEREST_RATE(), e.getR41_AVG_EFFECTIVE_RATE(), e.getR41_VOLUME(),
				e.getR42_LENDING(), e.getR42_NOMINAL_INTEREST_RATE(), e.getR42_AVG_EFFECTIVE_RATE(),
				e.getR42_VOLUME() };
	}

	private void saveSummary(M_INT_RATES_Summary_Entity e) {
		Object[] rVals = rFieldValues(e);
		Object[] params = new Object[rVals.length + 8];
		System.arraycopy(rVals, 0, params, 0, rVals.length);
		params[rVals.length] = e.getReportVersion();
		params[rVals.length + 1] = e.getReport_frequency();
		params[rVals.length + 2] = e.getReport_code();
		params[rVals.length + 3] = e.getReport_desc();
		params[rVals.length + 4] = e.getEntity_flg();
		params[rVals.length + 5] = e.getModify_flg();
		params[rVals.length + 6] = e.getDel_flg();
		params[rVals.length + 7] = e.getReportDate();
		jdbcTemplate.update("UPDATE BRRS_M_INT_RATES_SUMMARYTABLE SET " + R_FIELDS_SET
				+ ",REPORT_VERSION=?,REPORT_FREQUENCY=?,REPORT_CODE=?,REPORT_DESC=?,ENTITY_FLG=?,MODIFY_FLG=?,DEL_FLG=?"
				+ " WHERE REPORT_DATE=?", params);
	}

	private void saveDetail(M_INT_RATES_Detail_Entity e) {
		int cnt = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM BRRS_M_INT_RATES_DETAILTABLE WHERE REPORT_DATE=?",
				new Object[] { e.getReport_date() }, Integer.class);
		Object[] rVals = rFieldValues(e);
		if (cnt > 0) {
			Object[] params = new Object[rVals.length + 8];
			System.arraycopy(rVals, 0, params, 0, rVals.length);
			params[rVals.length] = e.getReport_version();
			params[rVals.length + 1] = e.getReport_frequency();
			params[rVals.length + 2] = e.getReport_code();
			params[rVals.length + 3] = e.getReport_desc();
			params[rVals.length + 4] = e.getEntity_flg();
			params[rVals.length + 5] = e.getModify_flg();
			params[rVals.length + 6] = e.getDel_flg();
			params[rVals.length + 7] = e.getReport_date();
			jdbcTemplate.update("UPDATE BRRS_M_INT_RATES_DETAILTABLE SET " + R_FIELDS_SET
					+ ",REPORT_VERSION=?,REPORT_FREQUENCY=?,REPORT_CODE=?,REPORT_DESC=?,ENTITY_FLG=?,MODIFY_FLG=?,DEL_FLG=?"
					+ " WHERE REPORT_DATE=?", params);
		} else {
			Object[] params = new Object[rVals.length + 8];
			System.arraycopy(rVals, 0, params, 0, rVals.length);
			params[rVals.length] = e.getReport_date();
			params[rVals.length + 1] = e.getReport_version();
			params[rVals.length + 2] = e.getReport_frequency();
			params[rVals.length + 3] = e.getReport_code();
			params[rVals.length + 4] = e.getReport_desc();
			params[rVals.length + 5] = e.getEntity_flg();
			params[rVals.length + 6] = e.getModify_flg();
			params[rVals.length + 7] = e.getDel_flg();
			jdbcTemplate.update("INSERT INTO BRRS_M_INT_RATES_DETAILTABLE (REPORT_DATE," + R_COLS
					+ ",REPORT_VERSION,REPORT_FREQUENCY,REPORT_CODE,REPORT_DESC,ENTITY_FLG,MODIFY_FLG,DEL_FLG) VALUES (?,"
					+ R_PLACEHOLDERS + ",?,?,?,?,?,?,?)", params);
		}
	}

	private void insertResubSummary(M_INT_RATES_RESUB_Summary_Entity e) {
		Object[] rVals = rFieldValues(e);
		Object[] params = new Object[rVals.length + 9];
		System.arraycopy(rVals, 0, params, 0, rVals.length);
		params[rVals.length] = e.getReport_date();
		params[rVals.length + 1] = e.getReport_version();
		params[rVals.length + 2] = e.getReportResubDate();
		params[rVals.length + 3] = e.getReport_frequency();
		params[rVals.length + 4] = e.getReport_code();
		params[rVals.length + 5] = e.getReport_desc();
		params[rVals.length + 6] = e.getEntity_flg();
		params[rVals.length + 7] = e.getModify_flg();
		params[rVals.length + 8] = e.getDel_flg();
		jdbcTemplate.update("INSERT INTO BRRS_M_INT_RATES_RESUB_SUMMARYTABLE (" + R_COLS
				+ ",REPORT_DATE,REPORT_VERSION,REPORT_RESUBDATE,REPORT_FREQUENCY,REPORT_CODE,REPORT_DESC,ENTITY_FLG,MODIFY_FLG,DEL_FLG) VALUES ("
				+ R_PLACEHOLDERS + ",?,?,?,?,?,?,?,?,?)", params);
	}

	private void insertResubDetail(M_INT_RATES_RESUB_Detail_Entity e) {
		Object[] rVals = rFieldValues(e);
		Object[] params = new Object[rVals.length + 9];
		System.arraycopy(rVals, 0, params, 0, rVals.length);
		params[rVals.length] = e.getReport_date();
		params[rVals.length + 1] = e.getReport_version();
		params[rVals.length + 2] = e.getReportResubDate();
		params[rVals.length + 3] = e.getReport_frequency();
		params[rVals.length + 4] = e.getReport_code();
		params[rVals.length + 5] = e.getReport_desc();
		params[rVals.length + 6] = e.getEntity_flg();
		params[rVals.length + 7] = e.getModify_flg();
		params[rVals.length + 8] = e.getDel_flg();
		jdbcTemplate.update("INSERT INTO BRRS_M_INT_RATES_RESUB_DETAILTABLE (" + R_COLS
				+ ",REPORT_DATE,REPORT_VERSION,REPORT_RESUBDATE,REPORT_FREQUENCY,REPORT_CODE,REPORT_DESC,ENTITY_FLG,MODIFY_FLG,DEL_FLG) VALUES ("
				+ R_PLACEHOLDERS + ",?,?,?,?,?,?,?,?,?)", params);
	}

	private void insertArchivalSummary(M_INT_RATES_Archival_Summary_Entity e) {
		Object[] rVals = rFieldValues(e);
		Object[] params = new Object[rVals.length + 9];
		System.arraycopy(rVals, 0, params, 0, rVals.length);
		params[rVals.length] = e.getReport_date();
		params[rVals.length + 1] = e.getReport_version();
		params[rVals.length + 2] = e.getReportResubDate();
		params[rVals.length + 3] = e.getReport_frequency();
		params[rVals.length + 4] = e.getReport_code();
		params[rVals.length + 5] = e.getReport_desc();
		params[rVals.length + 6] = e.getEntity_flg();
		params[rVals.length + 7] = e.getModify_flg();
		params[rVals.length + 8] = e.getDel_flg();
		jdbcTemplate.update("INSERT INTO BRRS_M_INT_RATES_ARCHIVALTABLE_SUMMARY (" + R_COLS
				+ ",REPORT_DATE,REPORT_VERSION,REPORT_RESUBDATE,REPORT_FREQUENCY,REPORT_CODE,REPORT_DESC,ENTITY_FLG,MODIFY_FLG,DEL_FLG) VALUES ("
				+ R_PLACEHOLDERS + ",?,?,?,?,?,?,?,?,?)", params);
	}

	private void insertArchivalDetail(M_INT_RATES_Archival_Detail_Entity e) {
		Object[] rVals = rFieldValues(e);
		Object[] params = new Object[rVals.length + 9];
		System.arraycopy(rVals, 0, params, 0, rVals.length);
		params[rVals.length] = e.getReport_date();
		params[rVals.length + 1] = e.getReport_version();
		params[rVals.length + 2] = e.getReportResubDate();
		params[rVals.length + 3] = e.getReport_frequency();
		params[rVals.length + 4] = e.getReport_code();
		params[rVals.length + 5] = e.getReport_desc();
		params[rVals.length + 6] = e.getEntity_flg();
		params[rVals.length + 7] = e.getModify_flg();
		params[rVals.length + 8] = e.getDel_flg();
		jdbcTemplate.update("INSERT INTO BRRS_M_INT_RATES_ARCHIVALTABLE_DETAIL (" + R_COLS
				+ ",REPORT_DATE,REPORT_VERSION,REPORT_RESUBDATE,REPORT_FREQUENCY,REPORT_CODE,REPORT_DESC,ENTITY_FLG,MODIFY_FLG,DEL_FLG) VALUES ("
				+ R_PLACEHOLDERS + ",?,?,?,?,?,?,?,?,?)", params);
	}

	// =========================================================
	// M_INT_RATES : Nominal Interest Rate (B) and Average Effective Rate (C) derived from GENERAL_MASTER_TABLE
	// Row 13 Mortgage (LA101, LA105), 14 Overdraft (OD101, OD103, OD105), 17 Personal (LA102),
	// 18 Other long term (LA015, LA104)  <- Loan Book (LOANB), staff excluded
	// Row 21 Current (CURRENT, CHECK), 22 Call, 23 Savings, 41 Other rates (recurring deposit) <- Deposit Book (DEPB), Pula
	// Row 35..40 Fixed deposits by original term <- Deposit General (DEPG), Pula, same buckets as M_DEP1
	// Not touched: rows 11, 12, 15, 16, 24, 34 (91 days), 32, 33, Volume column and the other manual rows.
	// =========================================================
	private static final int[] INT_RATES_DERIVED_ROWS = { 13, 14, 17, 18, 21, 22, 23, 35, 36, 37, 38, 39, 40, 41 };

	private void refreshRatesFromGeneralMaster(Date reportDate) {
		try {
			String sql =
				"WITH b AS (SELECT CASE " +
				"  WHEN REPORT_CODE = 'LOANB' AND RATE_OF_INTEREST >= 0 AND NVL(STAFF,'X') <> 'STAFF' AND SCHM_CODE IN ('LA101','LA105') THEN 13 " +
				"  WHEN REPORT_CODE = 'LOANB' AND RATE_OF_INTEREST >= 0 AND NVL(STAFF,'X') <> 'STAFF' AND SCHM_CODE IN ('OD101','OD103','OD105') THEN 14 " +
				"  WHEN REPORT_CODE = 'LOANB' AND RATE_OF_INTEREST >= 0 AND NVL(STAFF,'X') <> 'STAFF' AND SCHM_CODE = 'LA102' THEN 17 " +
				"  WHEN REPORT_CODE = 'LOANB' AND RATE_OF_INTEREST >= 0 AND NVL(STAFF,'X') <> 'STAFF' AND SCHM_CODE IN ('LA015','LA104') THEN 18 " +
				"  WHEN REPORT_CODE = 'DEPB' AND CURRENCY = 'BWP' AND RATE_OF_INTEREST >= 0 AND TYPE_OF_ACCOUNTS IN ('CURRENT','CHECK') THEN 21 " +
				"  WHEN REPORT_CODE = 'DEPB' AND CURRENCY = 'BWP' AND RATE_OF_INTEREST >= 0 AND TYPE_OF_ACCOUNTS = 'CALL' THEN 22 " +
				"  WHEN REPORT_CODE = 'DEPB' AND CURRENCY = 'BWP' AND RATE_OF_INTEREST >= 0 AND TYPE_OF_ACCOUNTS = 'SAVINGS' THEN 23 " +
				"  WHEN REPORT_CODE = 'DEPB' AND CURRENCY = 'BWP' AND TYPE_OF_ACCOUNTS = 'TERM DEPOSIT' AND UPPER(SCHM_DESC) LIKE 'RECURRING%' THEN 41 " +
				"  WHEN REPORT_CODE = 'DEPG' AND CURRENCY = 'BWP' THEN " +
				"    DECODE(BRRS.BRRS_M_DEP1_TERM_BUCKET(PERIOD),'1-2 months',35,'0-6 months',36,'7-12 months',37," +
				"           '13-18 months',38,'19-24 months',39,'Over 24 months',40) " +
				"END AS ROW_NO, RATE_OF_INTEREST, EFFECTIVE_INTEREST_RATE " +
				"FROM BRRS.GENERAL_MASTER_TABLE " +
				"WHERE DEL_FLG = 'N' AND REPORT_CODE IN ('LOANB','DEPB','DEPG') " +
				"AND REPORT_DATE >= TRUNC(?) AND REPORT_DATE < TRUNC(?) + 1) " +
				"SELECT ROW_NO, " +
				"CASE WHEN MIN(RNG) IS NULL THEN NULL ELSE TO_CHAR(MIN(RNG),'FM990.00') || '-' || TO_CHAR(MAX(RNG),'FM990.00') END AS B_RANGE, " +
				"TO_CHAR(ROUND(AVG(AVGV),2),'FM990.00') AS C_AVG " +
				"FROM (SELECT ROW_NO, " +
				"        CASE WHEN ROW_NO IN (13,14,17,18) THEN CASE WHEN RATE_OF_INTEREST > 0 THEN RATE_OF_INTEREST END " +
				"             ELSE RATE_OF_INTEREST END AS RNG, " +
				"        CASE WHEN ROW_NO IN (13,14,17,18,21,22,23) THEN EFFECTIVE_INTEREST_RATE * 100 " +
				"             ELSE RATE_OF_INTEREST END AS AVGV " +
				"      FROM b WHERE ROW_NO IS NOT NULL) " +
				"GROUP BY ROW_NO";

			List<java.util.Map<String, Object>> rows =
				jdbcTemplate.queryForList(sql, new Object[] { reportDate, reportDate });

			java.util.Map<Integer, String[]> values = new java.util.HashMap<Integer, String[]>();
			for (java.util.Map<String, Object> r : rows) {
				Integer rowNo = ((Number) r.get("ROW_NO")).intValue();
				Object bv = r.get("B_RANGE");
				Object cv = r.get("C_AVG");
				values.put(rowNo, new String[] { bv == null ? null : String.valueOf(bv),
						cv == null ? null : String.valueOf(cv) });
			}

			// Every derived cell is rewritten. Fixed-deposit bucket with no deposits => 0.00 (client rule), other rows => NULL
			StringBuilder set = new StringBuilder();
			List<Object> params = new ArrayList<Object>();
			for (int rowNo : INT_RATES_DERIVED_ROWS) {
				String[] v = values.get(rowNo);
				String b = v != null ? v[0] : null;
				String c = v != null ? v[1] : null;
				if (rowNo >= 35 && rowNo <= 40 && v == null) {
					b = "0.00";
					c = "0.00";
				}
				if (set.length() > 0) {
					set.append(",");
				}
				set.append("R").append(rowNo).append("_NOMINAL_INTEREST_RATE=?,R").append(rowNo)
						.append("_AVG_EFFECTIVE_RATE=?");
				params.add(b);
				params.add(c);
			}
			params.add(reportDate);

			jdbcTemplate.update("UPDATE BRRS_M_INT_RATES_SUMMARYTABLE SET " + set
					+ " WHERE TRUNC(REPORT_DATE) = TRUNC(?)", params.toArray());
			jdbcTemplate.update("UPDATE BRRS_M_INT_RATES_DETAILTABLE SET " + set
					+ " WHERE TRUNC(REPORT_DATE) = TRUNC(?)", params.toArray());

		} catch (Exception e) {
			// Never break the report view; existing stored values are shown if derivation fails
			logger.error("M_INT_RATES rate derivation failed for " + reportDate, e);
		}
	}

private String getishighestversion(Date reportDate, BigDecimal reportVersion) {

		String sql = "SELECT CASE " +
				"WHEN ? = MAX(REPORT_VERSION) THEN 'YES' " +
				"ELSE 'NO' END " +
				"FROM BRRS_M_INT_RATES_ARCHIVALTABLE_SUMMARY " +
				"WHERE TRUNC(REPORT_DATE) = TRUNC(?)";

		return jdbcTemplate.queryForObject(
				sql,
				new Object[]{reportVersion, reportDate},
				String.class
		);
	}

	public ModelAndView getM_INTRATESView(String reportId, String fromdate, String todate, String currency,
			String dtltype, Pageable pageable, String type, BigDecimal version, HttpServletRequest req1, Model md) {

		ModelAndView mv = new ModelAndView();

		String userid = (String) req1.getSession().getAttribute("USERID");
		System.out.println("User Id Maker and Checker: " + userid);
		String role = userProfileRep.getUserRole(userid);
		md.addAttribute("role", role);
		mv.addObject("role", role);
		System.out.println("Role: " + role);

		mv.addObject("type", type != null ? type : "");
		mv.addObject("dtltype", dtltype != null ? dtltype : "");
		mv.addObject("version", version);

		int pageSize = pageable.getPageSize();
		int currentPage = pageable.getPageNumber();
		int startItem = currentPage * pageSize;

		String allowdetail = "NO";

		try {

			// Parse only once
			Date d1 = dateformat.parse(todate);

			if (version != null) {
				allowdetail = getishighestversion(d1, version);
			}
			mv.addObject("allowdetail", allowdetail);
			System.out.println("AllowDetail (Highest Version): " + allowdetail);

			System.out.println("======= VIEW DEBUG =======");
			System.out.println("TYPE      : " + type);
			System.out.println("DTLTYPE   : " + dtltype);
			System.out.println("DATE      : " + d1);
			System.out.println("VERSION   : " + version);
			System.out.println("==========================");

			// ===========================================================
			// SUMMARY SECTION
			// ===========================================================

			// ---------- ARCHIVAL SUMMARY ----------
			if ("ARCHIVAL".equalsIgnoreCase(type) && version != null) {

				List<M_INT_RATES_Archival_Summary_Entity> T1Master = getArchivalSummaryByDateAndVersion(d1, version);

				System.out.println("Archival Summary Size : " + T1Master.size());

				mv.addObject("displaymode", "summary");
				mv.addObject("reportsummary", T1Master);
			}

			// ---------- RESUB SUMMARY ----------
			else if ("RESUB".equalsIgnoreCase(type) && version != null) {

				List<M_INT_RATES_RESUB_Summary_Entity> T1Master = getResubSummaryByDateAndVersion(d1, version);

				System.out.println("Resub Summary Size : " + T1Master.size());

				mv.addObject("displaymode", "resub");
				mv.addObject("reportsummary", T1Master);
			}

			// ---------- NORMAL SUMMARY ----------
			else {

				refreshRatesFromGeneralMaster(d1);

				List<M_INT_RATES_Summary_Entity> T1Master = getSummaryByDate(d1);

				System.out.println("Normal Summary Size : " + T1Master.size());

				mv.addObject("displaymode", "summary");
				mv.addObject("reportsummary", T1Master);
			}

			// ===========================================================
			// DETAIL SECTION
			// ===========================================================

			if ("detail".equalsIgnoreCase(dtltype)) {

				// ---------- ARCHIVAL DETAIL ----------
				if ("ARCHIVAL".equalsIgnoreCase(type) && version != null) {

					List<M_INT_RATES_Archival_Detail_Entity> T1Master = getArchivalDetailByDateAndVersion(d1, version);

					System.out.println("Archival Detail Size : " + T1Master.size());

					mv.addObject("displaymode", "detail");
					mv.addObject("reportsummary", T1Master);
				}

				// ---------- RESUB DETAIL
				// ---------------------------------------------------------------------------------------------------------------------------------
				else if ("RESUB".equalsIgnoreCase(type) && version != null) {

					List<M_INT_RATES_RESUB_Detail_Entity> T1Master = getResubDetailByDateAndVersion(d1, version);

					System.out.println("Resub Detail Size : " + T1Master.size());

					mv.addObject("displaymode", "resub");
					mv.addObject("reportsummary", T1Master);
				}

				// ---------- NORMAL DETAIL ----------
				else {

					List<M_INT_RATES_Detail_Entity> T1Master = getDetailByDate(d1);

					System.out.println("Normal Detail Size : " + T1Master.size());

					mv.addObject("displaymode", "detail");
					mv.addObject("reportsummary", T1Master);
				}
			}

		} catch (ParseException e) {
			e.printStackTrace();
			mv.addObject("allowdetail", allowdetail);
		}

		mv.setViewName("BRRS/M_INT_RATES");

		System.out.println("View set to: " + mv.getViewName());

		return mv;
	}
//	@Transactional
//	public void updateReport(M_INT_RATES_Summary_Entity updatedEntity) {
//
//	    System.out.println("Came to services");
//	    System.out.println("Report Date: " + updatedEntity.getReportDate());
//
//	    // 1️⃣ Fetch existing SUMMARY
//	     M_INT_RATES_Summary_Entity existingSummary =
//	            M_INT_RATES_Summary_Repo.findById(updatedEntity.getReportDate())
//	                    .orElseThrow(() -> new RuntimeException(
//	                            "Summary record not found for REPORT_DATE: " + updatedEntity.getReportDate()));
//
//	    // 2️⃣ Fetch or create DETAIL
//	      M_INT_RATES_Detail_Entity existingDetail =
//	            M_INT_RATES_Detail_Repo.findById(updatedEntity.getReportDate())
//	                    .orElseGet(() -> {
//	                          M_INT_RATES_Detail_Entity d = new   M_INT_RATES_Detail_Entity();
//	                        d.setReport_date(updatedEntity.getReportDate());
//	                        return d;
//	                    });
//
//	  try {
//			// 1️⃣ Loop through R14 to R100
//			for (int i = 11; i <= 42; i++) {
//				String prefix = "R" + i + "_";
//
//				String[] fields = { "LENDING", "NOMINAL_INTEREST_RATE", "AVG_EFFECTIVE_RATE", "VOLUME"};
//
//	            for (String field : fields) {
//
//	                String getterName = "get" + prefix + field;
//	                String setterName = "set" + prefix + field;
//
//	                try {
//	                    Method getter =
//	                              M_INT_RATES_Summary_Entity.class.getMethod(getterName);
//
//	                    Method summarySetter =
//	                              M_INT_RATES_Summary_Entity.class.getMethod(
//	                                    setterName, getter.getReturnType());
//
//	                    Method detailSetter =
//	                              M_INT_RATES_Detail_Entity.class.getMethod(
//	                                    setterName, getter.getReturnType());
//
//	                    Object newValue = getter.invoke(updatedEntity);
//
//	                    // ✅ set into SUMMARY
//	                    summarySetter.invoke(existingSummary, newValue);
//
//	                    // ✅ set into DETAIL
//	                    detailSetter.invoke(existingDetail, newValue);
//
//	                } catch (NoSuchMethodException e) {
//	                    // skip missing fields safely
//	                    continue;
//	                }
//	            }
//	        }
//
//	    } catch (Exception e) {
//	        throw new RuntimeException("Error while updating report fields", e);
//	    }
//
//	    // 3️⃣ Save BOTH (same transaction)
//	    M_INT_RATES_Summary_Repo.save(existingSummary);
//	    M_INT_RATES_Detail_Repo.save(existingDetail);
//	}

	@Transactional
	public void updateReport(M_INT_RATES_Summary_Entity updatedEntity) {
		System.out.println("Came to M_INT_RATES Unified Update");
		System.out.println("Report Date: " + updatedEntity.getReportDate());

		// 1. Fetch live summary record as baseline reference
		List<M_INT_RATES_Summary_Entity> summaryList = getSummaryByDate(updatedEntity.getReportDate());
		if (summaryList.isEmpty()) {
			throw new RuntimeException("Summary record not found for REPORT_DATE: " + updatedEntity.getReportDate());
		}
		M_INT_RATES_Summary_Entity liveSummary = summaryList.get(0);

		// 2. Fetch or create mod record copy (Declared final for lambda access if
		// needed)
		final M_INT_RATES_Summary_Entity modRecord = findMIntRatesModRecordByReportDate(
				updatedEntity.getReportDate()) != null
						? findMIntRatesModRecordByReportDate(updatedEntity.getReportDate())
						: new M_INT_RATES_Summary_Entity();

		if (findMIntRatesModRecordByReportDate(updatedEntity.getReportDate()) == null) {
			BeanUtils.copyProperties(liveSummary, modRecord);
		}

		// 3. Old copy for audit comparison
		M_INT_RATES_Summary_Entity oldcopy = new M_INT_RATES_Summary_Entity();
		BeanUtils.copyProperties(modRecord, oldcopy);

		String[] fields = { "LENDING", "NOMINAL_INTEREST_RATE", "AVG_EFFECTIVE_RATE", "VOLUME" };
		try {
			// Loop R11 → R42 with safe reflection and type handling
			for (int i = 11; i <= 42; i++) {
				String prefix = "R" + i + "_";

				for (String field : fields) {
					String getterName = "get" + prefix + field;
					String setterName = "set" + prefix + field;

					try {
						Method getter = M_INT_RATES_Summary_Entity.class.getMethod(getterName);
						Object value = getter.invoke(updatedEntity);

						// Nominal rate and average rate are text columns (a range such as 6.01-15.26 is allowed); row 24 keeps its old handling
						boolean isStringField = field.equals("LENDING")
								|| ((field.equals("NOMINAL_INTEREST_RATE") || field.equals("AVG_EFFECTIVE_RATE")) && i != 24);

						// Clean and sanitize string numbers to BigDecimal or null
						if (value instanceof String) {
							String valStr = ((String) value).trim();
							if (valStr.isEmpty()) {
								value = null;
							} else if (!isStringField) {
								try {
									value = new java.math.BigDecimal(valStr);
								} catch (NumberFormatException e) {
									value = null;
								}
							}
						}

						if (value == null && !isStringField) {
							continue;
						}

						// Safely find setter by name across class methods
						Method setter = null;
						for (Method m : M_INT_RATES_Summary_Entity.class.getMethods()) {
							if (m.getName().equals(setterName) && m.getParameterCount() == 1) {
								setter = m;
								break;
							}
						}

						if (setter != null) {
							Class<?> paramType = setter.getParameterTypes()[0];
							if (value != null && !paramType.isAssignableFrom(value.getClass())) {
								if (paramType.equals(String.class)) {
									value = value.toString();
								} else if (paramType.equals(java.math.BigDecimal.class) && value instanceof String) {
									value = new java.math.BigDecimal((String) value);
								}
							}
							setter.invoke(modRecord, value);
						}

					} catch (NoSuchMethodException e) {
						continue;
					} catch (Exception innerEx) {
						System.out.println("⚠ Error at Row " + i + ", Field " + field + ": " + innerEx.getMessage());
						throw innerEx;
					}
				}
			}

		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException("Error while updating M_INT_RATES fields: " + e.getMessage(), e);
		}

		// 4. Audit changes
		String changes = auditService.getChanges(oldcopy, modRecord);
		System.out.println("M_INT_RATES Changes Length = " + (changes != null ? changes.length() : 0));

		// 5. Set Maker-Checker Flags
		modRecord.setEntity_flg("Y");
		modRecord.setModify_flg("Y");
		modRecord.setDel_flg("N");

		// 6. Save into MOD Table ONLY (Live tables remain untouched until verification)
		saveMIntRatesModSummaryEntity(modRecord);
		System.out.println("✔ Record saved into BRRS_M_INT_RATES_MOD_SUMMARYTABLE for Checker Approval");

		// 7. Audit Log
		if (changes != null && !changes.isEmpty()) {
			if (changes.length() <= 2000) {
				auditService.compareEntitiesmanual(oldcopy, modRecord, updatedEntity.getReportDate().toString(),
						"M INT RATES Summary Screen", "BRRS_M_INT_RATES_MOD_SUMMARYTABLE");
			} else {
				System.out
						.println("Audit skipped because changes exceed 2000 characters. Length = " + changes.length());
			}
		}

		System.out.println("M_INT_RATES Summary Update Completed Successfully");
	}

	public void saveMIntRatesModSummaryEntity(M_INT_RATES_Summary_Entity entity) {
		NamedParameterJdbcTemplate namedParamJdbc = new NamedParameterJdbcTemplate(jdbcTemplate);

		String checkSql = "SELECT COUNT(*) FROM BRRS_M_INT_RATES_MOD_SUMMARYTABLE WHERE TRUNC(REPORT_DATE) = TRUNC(:reportDate)";
		MapSqlParameterSource checkParams = new MapSqlParameterSource("reportDate", entity.getReportDate());
		Integer count = namedParamJdbc.queryForObject(checkSql, checkParams, Integer.class);

		MapSqlParameterSource params = new MapSqlParameterSource().addValue("reportDate", entity.getReportDate())
				.addValue("entity_flg", entity.getEntity_flg()).addValue("modify_flg", entity.getModify_flg())
				.addValue("del_flg", entity.getDel_flg());

		String[] fields = { "LENDING", "NOMINAL_INTEREST_RATE", "AVG_EFFECTIVE_RATE", "VOLUME" };

		StringBuilder updateSetSql = new StringBuilder(
				"MODIFY_FLG = :modify_flg, ENTITY_FLG = :entity_flg, DEL_FLG = :del_flg");
		List<String> insertColumns = new ArrayList<>();
		List<String> insertValues = new ArrayList<>();

		insertColumns.add("REPORT_DATE");
		insertValues.add(":reportDate");
		insertColumns.add("ENTITY_FLG");
		insertValues.add(":entity_flg");
		insertColumns.add("MODIFY_FLG");
		insertValues.add(":modify_flg");
		insertColumns.add("DEL_FLG");
		insertValues.add(":del_flg");

		for (int i = 11; i <= 42; i++) {
			for (String field : fields) {
				String getterName = "getR" + i + "_" + field;
				String paramName = "r" + i + "_" + field.toLowerCase();
				String columnName = "R" + i + "_" + field;

				try {
					Method getter = M_INT_RATES_Summary_Entity.class.getMethod(getterName);
					Object value = getter.invoke(entity);

					// Nominal rate and average rate are text columns (a range such as 6.01-15.26 is allowed); row 24 keeps its old handling
					boolean isStringField = field.equals("LENDING")
							|| ((field.equals("NOMINAL_INTEREST_RATE") || field.equals("AVG_EFFECTIVE_RATE")) && i != 24);
					if (value instanceof String) {
						String valStr = ((String) value).trim();
						if (valStr.isEmpty()) {
							value = null;
						} else if (!isStringField) {
							try {
								value = new java.math.BigDecimal(valStr);
							} catch (NumberFormatException e) {
								value = null;
							}
						}
					}

					params.addValue(paramName, value);
					updateSetSql.append(", ").append(columnName).append(" = :").append(paramName);
					insertColumns.add(columnName);
					insertValues.add(":" + paramName);

				} catch (NoSuchMethodException e) {
					// Skip
				} catch (Exception e) {
					throw new RuntimeException("Error mapping column for M_INT_RATES MOD table: " + columnName, e);
				}
			}
		}

		if (count != null && count > 0) {
			String updateSql = "UPDATE BRRS_M_INT_RATES_MOD_SUMMARYTABLE SET " + updateSetSql.toString()
					+ " WHERE TRUNC(REPORT_DATE) = TRUNC(:reportDate)";
			namedParamJdbc.update(updateSql, params);
		} else {
			String insertSql = "INSERT INTO BRRS_M_INT_RATES_MOD_SUMMARYTABLE (" + String.join(", ", insertColumns)
					+ ") VALUES (" + String.join(", ", insertValues) + ")";
			namedParamJdbc.update(insertSql, params);
		}
	}

	@Transactional
	public void approveReport(Date reportDate) {
		// 1. Fetch pending modification record from M_INT_RATES MOD table
		M_INT_RATES_Summary_Entity modRecord = jdbcTemplate.queryForObject(
				"SELECT * FROM BRRS_M_INT_RATES_MOD_SUMMARYTABLE WHERE TRUNC(REPORT_DATE) = TRUNC(?) AND MODIFY_FLG = 'Y'",
				new BeanPropertyRowMapper<>(M_INT_RATES_Summary_Entity.class), reportDate);

		if (modRecord == null) {
			throw new RuntimeException("No pending modification found for approval on date: " + reportDate);
		}

		// 2. TRANSFER MOD VALUES TO LIVE SUMMARY AND DETAIL TABLES (Happens ONLY on
		// approval)
		transferMIntRatesData(null);

		// 3. Mark modified flag as 'N' (Approved) in the MOD table
		jdbcTemplate.update(
				"UPDATE BRRS_M_INT_RATES_MOD_SUMMARYTABLE SET MODIFY_FLG = 'N' WHERE TRUNC(REPORT_DATE) = TRUNC(?)",
				reportDate);

		System.out.println(
				"✔ M_INT_RATES Checker Approved Successfully: MOD values successfully transferred to Summary & Detail live tables.");
	}

	private void transferMIntRatesData(AuditServicesEntity auditRecord) {
		String dateSql = "SELECT MAX(REPORT_DATE) FROM BRRS_M_INT_RATES_MOD_SUMMARYTABLE";
		java.sql.Date reportDate = jdbcTemplate.queryForObject(dateSql, java.sql.Date.class);

		if (reportDate == null) {
			throw new IllegalStateException("No modified M_INT_RATES record available for verification.");
		}

		System.out.println("M_INT_RATES Report Date : " + reportDate);

		// Build column lists dynamically for rows 11 to 42
		StringBuilder setColumns = new StringBuilder();
		StringBuilder selectColumns = new StringBuilder();
		String[] fields = { "LENDING", "NOMINAL_INTEREST_RATE", "AVG_EFFECTIVE_RATE", "VOLUME" };

		for (int i = 11; i <= 42; i++) {
			for (String field : fields) {
				String col = "R" + i + "_" + field;
				setColumns.append(col).append(", ");
				selectColumns.append("S.").append(col).append(", ");
			}
		}
		setColumns.append("ENTITY_FLG, MODIFY_FLG, DEL_FLG");
		selectColumns.append("S.ENTITY_FLG, S.MODIFY_FLG, S.DEL_FLG");

		// 1. Update BRRS_M_INT_RATES_SUMMARYTABLE from MOD table
		String updateSummarySql = "UPDATE BRRS_M_INT_RATES_SUMMARYTABLE M SET (" + setColumns.toString() + ") = ("
				+ "    SELECT " + selectColumns.toString() + " FROM BRRS_M_INT_RATES_MOD_SUMMARYTABLE S "
				+ "    WHERE TRUNC(S.REPORT_DATE) = TRUNC(M.REPORT_DATE)" + ") WHERE TRUNC(M.REPORT_DATE) = TRUNC(?)";

		int summaryUpdated = jdbcTemplate.update(updateSummarySql, reportDate);

		if (summaryUpdated == 0) {
			throw new IllegalStateException("M_INT_RATES modification record not found for date : " + reportDate);
		}

		System.out.println("M_INT_RATES Summary Table Updated : " + summaryUpdated);

		// 2. Update BRRS_M_INT_RATES_DETAILTABLE from MOD table
		String updateDetailSql = updateSummarySql.replace("BRRS_M_INT_RATES_SUMMARYTABLE",
				"BRRS_M_INT_RATES_DETAILTABLE");
		int detailUpdated = jdbcTemplate.update(updateDetailSql, reportDate);

		System.out.println("M_INT_RATES Detail Table Updated : " + detailUpdated);

		// 3. Mark MOD record status as approved (MODIFY_FLG = 'N')
		String updateModSql = "UPDATE BRRS_M_INT_RATES_MOD_SUMMARYTABLE SET ENTITY_FLG='Y', MODIFY_FLG='N' WHERE TRUNC(REPORT_DATE)=TRUNC(?)";
		int modUpdated = jdbcTemplate.update(updateModSql, reportDate);

		System.out.println("M_INT_RATES MOD Updated : " + modUpdated);
		System.out.println("M_INT_RATES Verification and Transfer Completed Successfully");
	}

//	@Transactional
//	public void updateResubReport(M_INT_RATES_RESUB_Summary_Entity updatedEntity) {
//
//	    Date reportDate = updatedEntity.getReport_date();
//
//	    // ----------------------------------------------------
//	    // GET CURRENT VERSION FROM RESUB TABLE
//	    // ----------------------------------------------------
//
//	    BigDecimal maxResubVer =
//	        M_INT_RATES_resub_summary_repo.findMaxVersion(reportDate);
//
//	    if (maxResubVer == null)
//	        throw new RuntimeException("No record for: " + reportDate);
//
//	    BigDecimal newVersion = maxResubVer.add(BigDecimal.ONE);
//
//	    Date now = new Date();
//
//	    // ====================================================
//	    // 2️⃣ RESUB SUMMARY – FROM UPDATED VALUES
//	    // ====================================================
//
//	    M_INT_RATES_RESUB_Summary_Entity resubSummary =
//	        new M_INT_RATES_RESUB_Summary_Entity();
//
//	    BeanUtils.copyProperties(updatedEntity, resubSummary,
//	        "reportDate", "reportVersion", "reportResubDate");
//
//	    resubSummary.setReport_date(reportDate);
//	    resubSummary.setReport_version(newVersion);
//	    resubSummary.setReportResubDate(now);
//
//	    // ====================================================
//	    // 3️⃣ RESUB DETAIL – SAME UPDATED VALUES
//	    // ====================================================
//
//	    M_INT_RATES_RESUB_Detail_Entity resubDetail =
//	        new M_INT_RATES_RESUB_Detail_Entity();
//
//	    BeanUtils.copyProperties(updatedEntity, resubDetail,
//	        "reportDate", "reportVersion", "reportResubDate");
//
//	    resubDetail.setReport_date(reportDate);
//	    resubDetail.setReport_version(newVersion);
//	    resubDetail.setReportResubDate(now);
//
//	    // ====================================================
//	    // 4️⃣ ARCHIVAL SUMMARY – SAME VALUES + SAME VERSION
//	    // ====================================================
//
//	    M_INT_RATES_Archival_Summary_Entity archSummary =
//	        new M_INT_RATES_Archival_Summary_Entity();
//
//	    BeanUtils.copyProperties(updatedEntity, archSummary,
//	        "reportDate", "reportVersion", "reportResubDate");
//
//	    archSummary.setReport_date(reportDate);
//	    archSummary.setReport_version(newVersion);   // SAME VERSION
//	    archSummary.setReportResubDate(now);
//
//	    // ====================================================
//	    // 5️⃣ ARCHIVAL DETAIL – SAME VALUES + SAME VERSION
//	    // ====================================================
//
//	    M_INT_RATES_Archival_Detail_Entity archDetail =
//	        new M_INT_RATES_Archival_Detail_Entity();
//
//	    BeanUtils.copyProperties(updatedEntity, archDetail,
//	        "reportDate", "reportVersion", "reportResubDate");
//
//	    archDetail.setReport_date(reportDate);
//	    archDetail.setReport_version(newVersion);    // SAME VERSION
//	    archDetail.setReportResubDate(now);
//
//	    // ====================================================
//	    // 6️⃣ SAVE ALL WITH SAME DATA
//	    // ====================================================
//
//	    M_INT_RATES_resub_summary_repo.save(resubSummary);
//	    M_INT_RATES_resub_detail_repo.save(resubDetail);
//
//	    M_INT_RATES_Archival_Summary_Repo.save(archSummary);
//	    M_INT_RATES_Archival_Detail_Repo.save(archDetail);
//	}

	@Transactional
	public void updateResubReport(M_INT_RATES_RESUB_Summary_Entity updatedEntity) {

		Date reportDate = updatedEntity.getReport_date();

		// ----------------------------------------------------
		// GET CURRENT VERSION FROM RESUB TABLE
		// ----------------------------------------------------

		BigDecimal maxResubVer = findMaxResubVersion(reportDate);

		if (maxResubVer == null) {
			throw new RuntimeException("No record for: " + reportDate);
		}

		BigDecimal newVersion = maxResubVer.add(BigDecimal.ONE);

		Date now = new Date();

		// ====================================================
		// RESUB SUMMARY
		// ====================================================

		M_INT_RATES_RESUB_Summary_Entity resubSummary = new M_INT_RATES_RESUB_Summary_Entity();

		BeanUtils.copyProperties(updatedEntity, resubSummary, "reportDate", "reportVersion", "reportResubDate");

		resubSummary.setReport_date(reportDate);
		resubSummary.setReport_version(newVersion);
		resubSummary.setReportResubDate(now);

		// ====================================================
		// RESUB DETAIL
		// ====================================================

		M_INT_RATES_RESUB_Detail_Entity resubDetail = new M_INT_RATES_RESUB_Detail_Entity();

		BeanUtils.copyProperties(updatedEntity, resubDetail, "reportDate", "reportVersion", "reportResubDate");

		resubDetail.setReport_date(reportDate);
		resubDetail.setReport_version(newVersion);
		resubDetail.setReportResubDate(now);

		// ====================================================
		// ARCHIVAL SUMMARY
		// ====================================================

		M_INT_RATES_Archival_Summary_Entity archSummary = new M_INT_RATES_Archival_Summary_Entity();

		BeanUtils.copyProperties(updatedEntity, archSummary, "reportDate", "reportVersion", "reportResubDate");

		archSummary.setReport_date(reportDate);
		archSummary.setReport_version(newVersion);
		archSummary.setReportResubDate(now);

		// ====================================================
		// ARCHIVAL DETAIL
		// ====================================================

		M_INT_RATES_Archival_Detail_Entity archDetail = new M_INT_RATES_Archival_Detail_Entity();

		BeanUtils.copyProperties(updatedEntity, archDetail, "reportDate", "reportVersion", "reportResubDate");

		archDetail.setReport_date(reportDate);
		archDetail.setReport_version(newVersion);
		archDetail.setReportResubDate(now);

		// ====================================================
		// SAVE ALL
		// ====================================================

		insertResubSummary(resubSummary);
		insertResubDetail(resubDetail);

		insertArchivalSummary(archSummary);
		insertArchivalDetail(archDetail);

		// ====================================================
		// AUDIT
		// ====================================================

		ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();

		if (attrs != null) {

			HttpServletRequest request = attrs.getRequest();

			String userid = (String) request.getSession().getAttribute("USERID");

			auditService.createBusinessAudit(userid, "RESUBMIT", "M INT RATES Resub Summary", null,
					"BRRS_M_INT_RATES_RESUB_SUMMARYTABLE");
		}

		System.out.println("M_INT_RATES Resub Version Created Successfully : " + newVersion);
	}

	// Archival View
	public List<Object[]> getM_INT_RATESArchival() {
		List<Object[]> archivalList = new ArrayList<>();

		try {
			List<M_INT_RATES_Archival_Summary_Entity> repoData = getArchivalSummaryWithVersionAll();

			if (repoData != null && !repoData.isEmpty()) {
				for (M_INT_RATES_Archival_Summary_Entity entity : repoData) {
					Object[] row = new Object[] { entity.getReport_date(), entity.getReport_version(),
							entity.getReportResubDate() };
					archivalList.add(row);
				}

				System.out.println("Fetched " + archivalList.size() + " archival records");
				M_INT_RATES_Archival_Summary_Entity first = repoData.get(0);
				System.out.println("Latest archival version: " + first.getReport_version());
			} else {
				System.out.println("No archival data found.");
			}

		} catch (Exception e) {
			System.err.println("Error fetching M_INT_RATES  Archival data: " + e.getMessage());
			e.printStackTrace();
		}

		return archivalList;
	}

	/// RESUB VIEW

	public List<Object[]> getM_INTRATESResub() {
		List<Object[]> resubList = new ArrayList<>();
		try {
			List<M_INT_RATES_Archival_Summary_Entity> latestArchivalList = getArchivalSummaryWithVersionAll();

			if (latestArchivalList != null && !latestArchivalList.isEmpty()) {
				for (M_INT_RATES_Archival_Summary_Entity entity : latestArchivalList) {
					resubList.add(new Object[] { entity.getReport_date(), entity.getReport_version(),
							entity.getReportResubDate() });
				}
				System.out.println("Fetched " + resubList.size() + " record(s)");
			} else {
				System.out.println("No archival data found.");
			}

		} catch (Exception e) {
			System.err.println("Error fetching M_INT_RATES Resub data: " + e.getMessage());
			e.printStackTrace();
		}
		return resubList;
	}

	// Normal format Excel

	public byte[] getM_INTRATESExcel(String filename, String reportId, String fromdate, String todate, String currency,
			String dtltype, String type, String format, BigDecimal version) throws Exception {
		logger.info("Service: Starting Excel generation process in memory.");

		System.out.println("======= VIEW SCREEN =======");
		System.out.println("TYPE      : " + type);
		System.out.println("FORMAT      : " + format);
		System.out.println("DTLTYPE   : " + dtltype);
		System.out.println("DATE      : " + dateformat.parse(todate));
		System.out.println("VERSION   : " + version);
		System.out.println("==========================");

		// ARCHIVAL check
		if ("ARCHIVAL".equalsIgnoreCase(type) && version != null) {
			try {
				// Redirecting to Archival
				return getExcelM_INTRATESARCHIVAL(filename, reportId, fromdate, todate, currency, dtltype, type, format,
						version);
			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
		} else if ("RESUB".equalsIgnoreCase(type) && version != null) {
			logger.info("Service: Generating RESUB report for version {}", version);

			try {
				// ✅ Redirecting to Resub Excel
				return BRRS_M_INT_RATESResubExcel(filename, reportId, fromdate, todate, currency, dtltype, type, format,
						version);

			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
		} else {

			if ("email".equalsIgnoreCase(format) && version == null) {
				logger.info("Got format as Email");
				logger.info("Service: Generating Email report for version {}", version);
				return BRRS_M_INT_RATESEmailExcel(filename, reportId, fromdate, todate, currency, dtltype, type,
						version);
			} else {

				// Fetch data

				refreshRatesFromGeneralMaster(dateformat.parse(todate));

				List<M_INT_RATES_Summary_Entity> dataList = getSummaryByDate(dateformat.parse(todate));

				if (dataList.isEmpty()) {
					logger.warn("Service: No data found for BRRS_M_INT_RATES report. Returning empty result.");
					return new byte[0];
				}

				String templateDir = env.getProperty("output.exportpathtemp");
				String templateFileName = filename;
				System.out.println(filename);
				Path templatePath = Paths.get(templateDir, templateFileName);
				System.out.println(templatePath);

				logger.info("Service: Attempting to load template from path: {}", templatePath.toAbsolutePath());

				if (!Files.exists(templatePath)) {
					// This specific exception will be caught by the controller.
					throw new FileNotFoundException("Template file not found at: " + templatePath.toAbsolutePath());
				}
				if (!Files.isReadable(templatePath)) {
					// A specific exception for permission errors.
					throw new SecurityException("Template file exists but is not readable (check permissions): "
							+ templatePath.toAbsolutePath());
				}

				// This try-with-resources block is perfect. It guarantees all resources are
				// closed automatically.
				try (InputStream templateInputStream = Files.newInputStream(templatePath);
						Workbook workbook = WorkbookFactory.create(templateInputStream);
						ByteArrayOutputStream out = new ByteArrayOutputStream()) {

					Sheet sheet = workbook.getSheetAt(0);

					// --- Style Definitions ---
					CreationHelper createHelper = workbook.getCreationHelper();

					CellStyle dateStyle = workbook.createCellStyle();
					dateStyle.setDataFormat(createHelper.createDataFormat().getFormat("dd-MM-yyyy"));
					dateStyle.setBorderBottom(BorderStyle.THIN);
					dateStyle.setBorderTop(BorderStyle.THIN);
					dateStyle.setBorderLeft(BorderStyle.THIN);
					dateStyle.setBorderRight(BorderStyle.THIN);

					CellStyle textStyle = workbook.createCellStyle();
					textStyle.setBorderBottom(BorderStyle.THIN);
					textStyle.setBorderTop(BorderStyle.THIN);
					textStyle.setBorderLeft(BorderStyle.THIN);
					textStyle.setBorderRight(BorderStyle.THIN);

					// Create the font
					Font font = workbook.createFont();
					font.setFontHeightInPoints((short) 8); // size 8
					font.setFontName("Arial");

					CellStyle numberStyle = workbook.createCellStyle();
					// numberStyle.setDataFormat(createHelper.createDataFormat().getFormat("0.000"));
					numberStyle.setBorderBottom(BorderStyle.THIN);
					numberStyle.setBorderTop(BorderStyle.THIN);
					numberStyle.setBorderLeft(BorderStyle.THIN);
					numberStyle.setBorderRight(BorderStyle.THIN);
					numberStyle.setFont(font);
					// --- End of Style Definitions ---

					int startRow = 5;

					if (!dataList.isEmpty()) {
						for (int i = 0; i < dataList.size(); i++) {
							M_INT_RATES_Summary_Entity record = dataList.get(i);
							System.out.println("rownumber=" + startRow + i);
							Row row = sheet.getRow(startRow + i);
							if (row == null) {
								row = sheet.createRow(startRow + i);
							}

							// row6
							// Column B
							Cell cellBdate = row.createCell(2);
							if (record.getReportDate() != null) {
								cellBdate.setCellValue(record.getReportDate());
								cellBdate.setCellStyle(dateStyle);
							} else {
								cellBdate.setCellValue("");
								cellBdate.setCellStyle(textStyle);
							}

							// ROW 11
							row = sheet.getRow(10);

							Cell cell1 = row.createCell(1);
							if (record.getR11_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR11_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							Cell cell2 = row.createCell(2);
							if (record.getR11_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR11_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							Cell cell3 = row.createCell(3);
							if (record.getR11_VOLUME() != null) {
								cell3.setCellValue(record.getR11_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(11);
							if (row == null) {
								row = sheet.createRow(11);
							}

							cell1 = row.createCell(1);
							if (record.getR12_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR12_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR12_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR12_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR12_VOLUME() != null) {
								cell3.setCellValue(record.getR12_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(12);
							if (row == null) {
								row = sheet.createRow(12);
							}

							cell1 = row.createCell(1);
							if (record.getR13_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR13_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR13_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR13_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR13_VOLUME() != null) {
								cell3.setCellValue(record.getR13_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(13);
							if (row == null) {
								row = sheet.createRow(13);
							}

							cell1 = row.createCell(1);
							if (record.getR14_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR14_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR14_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR14_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR14_VOLUME() != null) {
								cell3.setCellValue(record.getR14_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(14);
							if (row == null) {
								row = sheet.createRow(14);
							}

							cell1 = row.createCell(1);
							if (record.getR15_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR15_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR15_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR15_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR15_VOLUME() != null) {
								cell3.setCellValue(record.getR15_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(15);
							if (row == null) {
								row = sheet.createRow(15);
							}

							cell1 = row.createCell(1);
							if (record.getR16_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR16_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR16_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR16_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR16_VOLUME() != null) {
								cell3.setCellValue(record.getR16_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(16);
							if (row == null) {
								row = sheet.createRow(16);
							}

							cell1 = row.createCell(1);
							if (record.getR17_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR17_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR17_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR17_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR17_VOLUME() != null) {
								cell3.setCellValue(record.getR17_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(17);
							if (row == null) {
								row = sheet.createRow(17);
							}

							cell1 = row.createCell(1);
							if (record.getR18_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR18_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR18_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR18_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR18_VOLUME() != null) {
								cell3.setCellValue(record.getR18_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(18);
							if (row == null) {
								row = sheet.createRow(18);
							}

							cell1 = row.createCell(1);
							if (record.getR19_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR19_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR19_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR19_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR19_VOLUME() != null) {
								cell3.setCellValue(record.getR19_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(19);
							if (row == null) {
								row = sheet.createRow(19);
							}

							cell1 = row.createCell(1);
							if (record.getR20_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR20_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR20_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR20_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR20_VOLUME() != null) {
								cell3.setCellValue(record.getR20_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(20);
							if (row == null) {
								row = sheet.createRow(20);
							}

							cell1 = row.createCell(1);
							if (record.getR21_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR21_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR21_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR21_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR21_VOLUME() != null) {
								cell3.setCellValue(record.getR21_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(21);
							if (row == null) {
								row = sheet.createRow(21);
							}

							cell1 = row.createCell(1);
							if (record.getR22_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR22_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR22_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR22_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR22_VOLUME() != null) {
								cell3.setCellValue(record.getR22_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(22);
							if (row == null) {
								row = sheet.createRow(22);
							}

							cell1 = row.createCell(1);
							if (record.getR23_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR23_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR23_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR23_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR23_VOLUME() != null) {
								cell3.setCellValue(record.getR23_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(24);
							if (row == null) {
								row = sheet.createRow(24);
							}

							cell1 = row.createCell(1);
							if (record.getR25_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR25_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR25_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR25_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR25_VOLUME() != null) {
								cell3.setCellValue(record.getR25_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(25);
							if (row == null) {
								row = sheet.createRow(25);
							}

							cell1 = row.createCell(1);
							if (record.getR26_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR26_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR26_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR26_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR26_VOLUME() != null) {
								cell3.setCellValue(record.getR26_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(26);
							if (row == null) {
								row = sheet.createRow(26);
							}

							cell1 = row.createCell(1);
							if (record.getR27_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR27_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR27_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR27_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR27_VOLUME() != null) {
								cell3.setCellValue(record.getR27_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(27);
							if (row == null) {
								row = sheet.createRow(27);
							}

							cell1 = row.createCell(1);
							if (record.getR28_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR28_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR28_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR28_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR28_VOLUME() != null) {
								cell3.setCellValue(record.getR28_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(28);
							if (row == null) {
								row = sheet.createRow(28);
							}

							cell1 = row.createCell(1);
							if (record.getR29_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR29_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR29_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR29_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR29_VOLUME() != null) {
								cell3.setCellValue(record.getR29_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(29);
							if (row == null) {
								row = sheet.createRow(29);
							}

							cell1 = row.createCell(1);
							if (record.getR30_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR30_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR30_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR30_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR30_VOLUME() != null) {
								cell3.setCellValue(record.getR30_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(30);
							if (row == null) {
								row = sheet.createRow(30);
							}

							cell1 = row.createCell(1);
							if (record.getR31_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR31_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR31_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR31_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR31_VOLUME() != null) {
								cell3.setCellValue(record.getR31_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(31);
							if (row == null) {
								row = sheet.createRow(31);
							}

							cell1 = row.createCell(1);
							if (record.getR32_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR32_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR32_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR32_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR32_VOLUME() != null) {
								cell3.setCellValue(record.getR32_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(32);
							if (row == null) {
								row = sheet.createRow(32);
							}

							cell1 = row.createCell(1);
							if (record.getR33_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR33_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR33_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR33_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR33_VOLUME() != null) {
								cell3.setCellValue(record.getR33_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(33);
							if (row == null) {
								row = sheet.createRow(33);
							}

							cell1 = row.createCell(1);
							if (record.getR34_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR34_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR34_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR34_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR34_VOLUME() != null) {
								cell3.setCellValue(record.getR34_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(34);
							if (row == null) {
								row = sheet.createRow(34);
							}

							cell1 = row.createCell(1);
							if (record.getR35_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR35_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR35_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR35_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR35_VOLUME() != null) {
								cell3.setCellValue(record.getR35_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(35);
							if (row == null) {
								row = sheet.createRow(35);
							}

							cell1 = row.createCell(1);
							if (record.getR36_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR36_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR36_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR36_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR36_VOLUME() != null) {
								cell3.setCellValue(record.getR36_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(36);
							if (row == null) {
								row = sheet.createRow(36);
							}

							cell1 = row.createCell(1);
							if (record.getR37_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR37_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR37_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR37_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR37_VOLUME() != null) {
								cell3.setCellValue(record.getR37_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(37);
							if (row == null) {
								row = sheet.createRow(37);
							}

							cell1 = row.createCell(1);
							if (record.getR38_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR38_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR38_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR38_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR38_VOLUME() != null) {
								cell3.setCellValue(record.getR38_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(38);
							if (row == null) {
								row = sheet.createRow(38);
							}

							cell1 = row.createCell(1);
							if (record.getR39_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR39_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR39_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR39_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR39_VOLUME() != null) {
								cell3.setCellValue(record.getR39_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(39);
							if (row == null) {
								row = sheet.createRow(39);
							}

							cell1 = row.createCell(1);
							if (record.getR40_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR40_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR40_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR40_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR40_VOLUME() != null) {
								cell3.setCellValue(record.getR40_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

							row = sheet.getRow(40);
							if (row == null) {
								row = sheet.createRow(40);
							}

							cell1 = row.createCell(1);
							if (record.getR41_NOMINAL_INTEREST_RATE() != null) {
								cell1.setCellValue(record.getR41_NOMINAL_INTEREST_RATE());
								cell1.setCellStyle(textStyle);
							} else {
								cell1.setCellValue("");
								cell1.setCellStyle(textStyle);
							}

							cell2 = row.createCell(2);
							if (record.getR41_AVG_EFFECTIVE_RATE() != null) {
								cell2.setCellValue(record.getR41_AVG_EFFECTIVE_RATE());
								cell2.setCellStyle(textStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							cell3 = row.createCell(3);
							if (record.getR41_VOLUME() != null) {
								cell3.setCellValue(record.getR41_VOLUME().doubleValue());
								cell3.setCellStyle(numberStyle);
							} else {
								cell3.setCellValue("");
								cell3.setCellStyle(textStyle);
							}

						}
						workbook.setForceFormulaRecalculation(true);
					} else {

					}

					// Write the final workbook content to the in-memory stream.
					workbook.write(out);

					logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());

					// audit service summary format

					ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder
							.getRequestAttributes();
					if (attrs != null) {
						HttpServletRequest request = attrs.getRequest();
						String userid = (String) request.getSession().getAttribute("USERID");
						auditService.createBusinessAudit(userid, "DOWNLOAD", "M_INT_RATES SUMMARY", null,
								"BRRS_M_INT_RATES_SUMMARYTABLE");
					}

					return out.toByteArray();
				}
			}
		}
	}

	// Normal Email Excel
	public byte[] BRRS_M_INT_RATESEmailExcel(String filename, String reportId, String fromdate, String todate,
			String currency, String dtltype, String type, BigDecimal version) throws Exception {

		logger.info("Service: Starting Email Excel generation process in memory.");

		if ("ARCHIVAL".equalsIgnoreCase(type) && version != null) {
			try {
				// Redirecting to Archival
				return BRRS_M_INT_RATESARCHIVALEmailExcel(filename, reportId, fromdate, todate, currency, dtltype, type,
						version);
			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
		} else if ("RESUB".equalsIgnoreCase(type) && version != null) {
			logger.info("Service: Generating RESUB report for version {}", version);

			try {
				// ✅ Redirecting to Resub Excel
				return BRRS_M_INT_RATESEmailResubExcel(filename, reportId, fromdate, todate, currency, dtltype, type,
						version);

			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
		} else {
			refreshRatesFromGeneralMaster(dateformat.parse(todate));

			List<M_INT_RATES_Summary_Entity> dataList = getSummaryByDate(dateformat.parse(todate));

			if (dataList.isEmpty()) {
				logger.warn("Service: No data found for BRRS_M_INT_RATES report. Returning empty result.");
				return new byte[0];
			}

			String templateDir = env.getProperty("output.exportpathtemp");
			String templateFileName = filename;
			System.out.println(filename);
			Path templatePath = Paths.get(templateDir, templateFileName);
			System.out.println(templatePath);

			logger.info("Service: Attempting to load template from path: {}", templatePath.toAbsolutePath());

			if (!Files.exists(templatePath)) {
				// This specific exception will be caught by the controller.
				throw new FileNotFoundException("Template file not found at: " + templatePath.toAbsolutePath());
			}
			if (!Files.isReadable(templatePath)) {
				// A specific exception for permission errors.
				throw new SecurityException("Template file exists but is not readable (check permissions): "
						+ templatePath.toAbsolutePath());
			}

			// This try-with-resources block is perfect. It guarantees all resources are
			// closed automatically.
			try (InputStream templateInputStream = Files.newInputStream(templatePath);
					Workbook workbook = WorkbookFactory.create(templateInputStream);
					ByteArrayOutputStream out = new ByteArrayOutputStream()) {

				Sheet sheet = workbook.getSheetAt(0);

				// --- Style Definitions ---
				CreationHelper createHelper = workbook.getCreationHelper();

				CellStyle dateStyle = workbook.createCellStyle();
				dateStyle.setDataFormat(createHelper.createDataFormat().getFormat("dd-MM-yyyy"));
				dateStyle.setBorderBottom(BorderStyle.THIN);
				dateStyle.setBorderTop(BorderStyle.THIN);
				dateStyle.setBorderLeft(BorderStyle.THIN);
				dateStyle.setBorderRight(BorderStyle.THIN);

				CellStyle textStyle = workbook.createCellStyle();
				textStyle.setBorderBottom(BorderStyle.THIN);
				textStyle.setBorderTop(BorderStyle.THIN);
				textStyle.setBorderLeft(BorderStyle.THIN);
				textStyle.setBorderRight(BorderStyle.THIN);

				// Create the font
				Font font = workbook.createFont();
				font.setFontHeightInPoints((short) 8); // size 8
				font.setFontName("Arial");

				CellStyle numberStyle = workbook.createCellStyle();
				// numberStyle.setDataFormat(createHelper.createDataFormat().getFormat("0.000"));
				numberStyle.setBorderBottom(BorderStyle.THIN);
				numberStyle.setBorderTop(BorderStyle.THIN);
				numberStyle.setBorderLeft(BorderStyle.THIN);
				numberStyle.setBorderRight(BorderStyle.THIN);
				numberStyle.setFont(font);
				// --- End of Style Definitions ---

				int startRow = 5;

				if (!dataList.isEmpty()) {
					for (int i = 0; i < dataList.size(); i++) {
						M_INT_RATES_Summary_Entity record = dataList.get(i);
						System.out.println("rownumber=" + startRow + i);
						Row row = sheet.getRow(startRow + i);
						if (row == null) {
							row = sheet.createRow(startRow + i);
						}

						// row6
						// Column B
						Cell cellBdate = row.createCell(2);
						if (record.getReportDate() != null) {
							cellBdate.setCellValue(record.getReportDate());
							cellBdate.setCellStyle(dateStyle);
						} else {
							cellBdate.setCellValue("");
							cellBdate.setCellStyle(textStyle);
						}

						// ROW 11
						row = sheet.getRow(10);

						Cell cell1 = row.createCell(1);
						if (record.getR11_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR11_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						Cell cell2 = row.createCell(2);
						if (record.getR11_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR11_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(11);
						if (row == null) {
							row = sheet.createRow(11);
						}

						cell1 = row.createCell(1);
						if (record.getR12_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR12_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR12_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR12_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(12);
						if (row == null) {
							row = sheet.createRow(12);
						}

						cell1 = row.createCell(1);
						if (record.getR13_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR13_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR13_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR13_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(13);
						if (row == null) {
							row = sheet.createRow(13);
						}

						cell1 = row.createCell(1);
						if (record.getR14_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR14_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR14_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR14_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(14);
						if (row == null) {
							row = sheet.createRow(14);
						}

						cell1 = row.createCell(1);
						if (record.getR15_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR15_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR15_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR15_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(15);
						if (row == null) {
							row = sheet.createRow(15);
						}

						cell1 = row.createCell(1);
						if (record.getR16_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR16_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR16_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR16_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(16);
						if (row == null) {
							row = sheet.createRow(16);
						}

						cell1 = row.createCell(1);
						if (record.getR17_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR17_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR17_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR17_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(17);
						if (row == null) {
							row = sheet.createRow(17);
						}

						cell1 = row.createCell(1);
						if (record.getR18_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR18_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR18_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR18_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(18);
						if (row == null) {
							row = sheet.createRow(18);
						}

						cell1 = row.createCell(1);
						if (record.getR19_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR19_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR19_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR19_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(19);
						if (row == null) {
							row = sheet.createRow(19);
						}

						cell1 = row.createCell(1);
						if (record.getR20_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR20_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR20_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR20_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(20);
						if (row == null) {
							row = sheet.createRow(20);
						}

						cell1 = row.createCell(1);
						if (record.getR21_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR21_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR21_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR21_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(21);
						if (row == null) {
							row = sheet.createRow(21);
						}

						cell1 = row.createCell(1);
						if (record.getR22_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR22_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR22_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR22_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(22);
						if (row == null) {
							row = sheet.createRow(22);
						}

						cell1 = row.createCell(1);
						if (record.getR23_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR23_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR23_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR23_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(23);
						if (row == null) {
							row = sheet.createRow(23);
						}

						cell1 = row.createCell(1);
						if (record.getR31_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR31_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR31_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR31_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(24);
						if (row == null) {
							row = sheet.createRow(24);
						}

						cell1 = row.createCell(1);
						if (record.getR32_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR32_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR32_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR32_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(25);
						if (row == null) {
							row = sheet.createRow(25);
						}

						cell1 = row.createCell(1);
						if (record.getR33_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR33_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR33_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR33_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(26);
						if (row == null) {
							row = sheet.createRow(33);
						}

						cell1 = row.createCell(1);
						if (record.getR34_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR34_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR34_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR34_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(27);
						if (row == null) {
							row = sheet.createRow(27);
						}

						cell1 = row.createCell(1);
						if (record.getR35_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR35_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR35_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR35_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(28);
						if (row == null) {
							row = sheet.createRow(28);
						}

						cell1 = row.createCell(1);
						if (record.getR36_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR36_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR36_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR36_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(29);
						if (row == null) {
							row = sheet.createRow(29);
						}

						cell1 = row.createCell(1);
						if (record.getR37_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR37_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR37_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR37_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(30);
						if (row == null) {
							row = sheet.createRow(30);
						}

						cell1 = row.createCell(1);
						if (record.getR38_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR38_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR38_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR38_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(31);
						if (row == null) {
							row = sheet.createRow(31);
						}

						cell1 = row.createCell(1);
						if (record.getR39_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR39_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR39_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR39_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(32);
						if (row == null) {
							row = sheet.createRow(32);
						}

						cell1 = row.createCell(1);
						if (record.getR40_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR40_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR40_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR40_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						row = sheet.getRow(33);
						if (row == null) {
							row = sheet.createRow(33);
						}

						cell1 = row.createCell(1);
						if (record.getR41_NOMINAL_INTEREST_RATE() != null) {
							cell1.setCellValue(record.getR41_NOMINAL_INTEREST_RATE());
							cell1.setCellStyle(textStyle);
						} else {
							cell1.setCellValue("");
							cell1.setCellStyle(textStyle);
						}

						cell2 = row.createCell(2);
						if (record.getR41_AVG_EFFECTIVE_RATE() != null) {
							cell2.setCellValue(record.getR41_AVG_EFFECTIVE_RATE());
							cell2.setCellStyle(textStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

					}
					workbook.setForceFormulaRecalculation(true);
				} else {

				}

				// Write the final workbook content to the in-memory stream.
				workbook.write(out);

				logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());

				// audit service summary email

				ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
				if (attrs != null) {
					HttpServletRequest request = attrs.getRequest();
					String userid = (String) request.getSession().getAttribute("USERID");
					auditService.createBusinessAudit(userid, "DOWNLOAD", "M_INT_RATES EMAIL SUMMARY", null,
							"BRRS_M_INT_RATES_SUMMARYTABLE");
				}

				return out.toByteArray();
			}
		}
	}

	// Archival format excel
	public byte[] getExcelM_INTRATESARCHIVAL(String filename, String reportId, String fromdate, String todate,
			String currency, String dtltype, String type, String format, BigDecimal version) throws Exception {

		logger.info("Service: Starting Excel generation process in memory in Archival.");

		if ("email".equalsIgnoreCase(format) && version != null) {
			try {
				// Redirecting to Archival
				return BRRS_M_INT_RATESARCHIVALEmailExcel(filename, reportId, fromdate, todate, currency, dtltype, type,
						version);
			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
		}

		List<M_INT_RATES_Archival_Summary_Entity> dataList = getArchivalSummaryByDateAndVersion(
				dateformat.parse(todate), version);

		if (dataList.isEmpty()) {
			logger.warn("Service: No data found for M_INT_RATES report. Returning empty result.");
			return new byte[0];
		}

		String templateDir = env.getProperty("output.exportpathtemp");
		String templateFileName = filename;
		System.out.println(filename);
		Path templatePath = Paths.get(templateDir, templateFileName);
		System.out.println(templatePath);

		logger.info("Service: Attempting to load template from path: {}", templatePath.toAbsolutePath());

		if (!Files.exists(templatePath)) {
			// This specific exception will be caught by the controller.
			throw new FileNotFoundException("Template file not found at: " + templatePath.toAbsolutePath());
		}
		if (!Files.isReadable(templatePath)) {
			// A specific exception for permission errors.
			throw new SecurityException(
					"Template file exists but is not readable (check permissions): " + templatePath.toAbsolutePath());
		}

		// This try-with-resources block is perfect. It guarantees all resources are
		// closed automatically.
		try (InputStream templateInputStream = Files.newInputStream(templatePath);
				Workbook workbook = WorkbookFactory.create(templateInputStream);
				ByteArrayOutputStream out = new ByteArrayOutputStream()) {

			Sheet sheet = workbook.getSheetAt(0);

			// --- Style Definitions ---
			CreationHelper createHelper = workbook.getCreationHelper();

			CellStyle dateStyle = workbook.createCellStyle();
			dateStyle.setDataFormat(createHelper.createDataFormat().getFormat("dd-MM-yyyy"));
			dateStyle.setBorderBottom(BorderStyle.THIN);
			dateStyle.setBorderTop(BorderStyle.THIN);
			dateStyle.setBorderLeft(BorderStyle.THIN);
			dateStyle.setBorderRight(BorderStyle.THIN);

			CellStyle textStyle = workbook.createCellStyle();
			textStyle.setBorderBottom(BorderStyle.THIN);
			textStyle.setBorderTop(BorderStyle.THIN);
			textStyle.setBorderLeft(BorderStyle.THIN);
			textStyle.setBorderRight(BorderStyle.THIN);

			// Create the font
			Font font = workbook.createFont();
			font.setFontHeightInPoints((short) 8); // size 8
			font.setFontName("Arial");

			CellStyle numberStyle = workbook.createCellStyle();
			// numberStyle.setDataFormat(createHelper.createDataFormat().getFormat("0.000"));
			numberStyle.setBorderBottom(BorderStyle.THIN);
			numberStyle.setBorderTop(BorderStyle.THIN);
			numberStyle.setBorderLeft(BorderStyle.THIN);
			numberStyle.setBorderRight(BorderStyle.THIN);
			numberStyle.setFont(font);
			// --- End of Style Definitions ---

			int startRow = 5;

			if (!dataList.isEmpty()) {
				for (int i = 0; i < dataList.size(); i++) {
					M_INT_RATES_Archival_Summary_Entity record = dataList.get(i);
					System.out.println("rownumber=" + startRow + i);
					Row row = sheet.getRow(startRow + i);
					if (row == null) {
						row = sheet.createRow(startRow + i);
					}

					// row6
					// Column B
					Cell cellBdate = row.createCell(2);
					if (record.getReport_date() != null) {
						cellBdate.setCellValue(record.getReport_date());
						cellBdate.setCellStyle(dateStyle);
					} else {
						cellBdate.setCellValue("");
						cellBdate.setCellStyle(textStyle);
					}

					// ROW 11
					row = sheet.getRow(10);

					Cell cell1 = row.createCell(1);
					if (record.getR11_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR11_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					Cell cell2 = row.createCell(2);
					if (record.getR11_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR11_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					Cell cell3 = row.createCell(3);
					if (record.getR11_VOLUME() != null) {
						cell3.setCellValue(record.getR11_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(11);
					if (row == null) {
						row = sheet.createRow(11);
					}

					cell1 = row.createCell(1);
					if (record.getR12_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR12_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR12_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR12_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR12_VOLUME() != null) {
						cell3.setCellValue(record.getR12_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(12);
					if (row == null) {
						row = sheet.createRow(12);
					}

					cell1 = row.createCell(1);
					if (record.getR13_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR13_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR13_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR13_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR13_VOLUME() != null) {
						cell3.setCellValue(record.getR13_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(13);
					if (row == null) {
						row = sheet.createRow(13);
					}

					cell1 = row.createCell(1);
					if (record.getR14_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR14_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR14_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR14_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR14_VOLUME() != null) {
						cell3.setCellValue(record.getR14_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(14);
					if (row == null) {
						row = sheet.createRow(14);
					}

					cell1 = row.createCell(1);
					if (record.getR15_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR15_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR15_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR15_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR15_VOLUME() != null) {
						cell3.setCellValue(record.getR15_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(15);
					if (row == null) {
						row = sheet.createRow(15);
					}

					cell1 = row.createCell(1);
					if (record.getR16_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR16_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR16_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR16_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR16_VOLUME() != null) {
						cell3.setCellValue(record.getR16_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(16);
					if (row == null) {
						row = sheet.createRow(16);
					}

					cell1 = row.createCell(1);
					if (record.getR17_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR17_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR17_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR17_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR17_VOLUME() != null) {
						cell3.setCellValue(record.getR17_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(17);
					if (row == null) {
						row = sheet.createRow(17);
					}

					cell1 = row.createCell(1);
					if (record.getR18_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR18_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR18_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR18_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR18_VOLUME() != null) {
						cell3.setCellValue(record.getR18_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(18);
					if (row == null) {
						row = sheet.createRow(18);
					}

					cell1 = row.createCell(1);
					if (record.getR19_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR19_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR19_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR19_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR19_VOLUME() != null) {
						cell3.setCellValue(record.getR19_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(19);
					if (row == null) {
						row = sheet.createRow(19);
					}

					cell1 = row.createCell(1);
					if (record.getR20_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR20_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR20_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR20_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR20_VOLUME() != null) {
						cell3.setCellValue(record.getR20_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(20);
					if (row == null) {
						row = sheet.createRow(20);
					}

					cell1 = row.createCell(1);
					if (record.getR21_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR21_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR21_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR21_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR21_VOLUME() != null) {
						cell3.setCellValue(record.getR21_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(21);
					if (row == null) {
						row = sheet.createRow(21);
					}

					cell1 = row.createCell(1);
					if (record.getR22_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR22_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR22_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR22_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR22_VOLUME() != null) {
						cell3.setCellValue(record.getR22_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(22);
					if (row == null) {
						row = sheet.createRow(22);
					}

					cell1 = row.createCell(1);
					if (record.getR23_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR23_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR23_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR23_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR23_VOLUME() != null) {
						cell3.setCellValue(record.getR23_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					/*
					 * // ----------------- R24 ----------------- row = sheet.getRow(23); // R24 =
					 * Excel row 24 (index 23) if (row == null) { row = sheet.createRow(23); }
					 * 
					 * cell1 = row.createCell(1); if (record.getR24_NOMINAL_INTEREST_RATE() != null)
					 * { cell1.setCellValue(record.getR24_NOMINAL_INTEREST_RATE()); // <-- use text
					 * if 200-200 cell1.setCellStyle(textStyle); } else { cell1.setCellValue("");
					 * cell1.setCellStyle(textStyle); }
					 * 
					 * cell2 = row.createCell(2); if (record.getR24_AVG_EFFECTIVE_RATE() != null) {
					 * cell2.setCellValue(record.getR24_AVG_EFFECTIVE_RATE());
					 * cell2.setCellStyle(textStyle); } else { cell2.setCellValue("");
					 * cell2.setCellStyle(textStyle); }
					 */

					row = sheet.getRow(24);
					if (row == null) {
						row = sheet.createRow(24);
					}

					cell1 = row.createCell(1);
					if (record.getR25_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR25_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR25_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR25_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR25_VOLUME() != null) {
						cell3.setCellValue(record.getR25_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(25);
					if (row == null) {
						row = sheet.createRow(25);
					}

					cell1 = row.createCell(1);
					if (record.getR26_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR26_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR26_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR26_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR26_VOLUME() != null) {
						cell3.setCellValue(record.getR26_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(26);
					if (row == null) {
						row = sheet.createRow(26);
					}

					cell1 = row.createCell(1);
					if (record.getR27_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR27_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR27_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR27_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR27_VOLUME() != null) {
						cell3.setCellValue(record.getR27_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(27);
					if (row == null) {
						row = sheet.createRow(27);
					}

					cell1 = row.createCell(1);
					if (record.getR28_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR28_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR28_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR28_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR28_VOLUME() != null) {
						cell3.setCellValue(record.getR28_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(28);
					if (row == null) {
						row = sheet.createRow(28);
					}

					cell1 = row.createCell(1);
					if (record.getR29_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR29_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR29_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR29_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR29_VOLUME() != null) {
						cell3.setCellValue(record.getR29_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(29);
					if (row == null) {
						row = sheet.createRow(29);
					}

					cell1 = row.createCell(1);
					if (record.getR30_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR30_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR30_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR30_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR30_VOLUME() != null) {
						cell3.setCellValue(record.getR30_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(30);
					if (row == null) {
						row = sheet.createRow(30);
					}

					cell1 = row.createCell(1);
					if (record.getR31_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR31_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR31_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR31_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR31_VOLUME() != null) {
						cell3.setCellValue(record.getR31_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(31);
					if (row == null) {
						row = sheet.createRow(31);
					}

					cell1 = row.createCell(1);
					if (record.getR32_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR32_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR32_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR32_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR32_VOLUME() != null) {
						cell3.setCellValue(record.getR32_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(32);
					if (row == null) {
						row = sheet.createRow(32);
					}

					cell1 = row.createCell(1);
					if (record.getR33_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR33_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR33_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR33_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR33_VOLUME() != null) {
						cell3.setCellValue(record.getR33_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(33);
					if (row == null) {
						row = sheet.createRow(33);
					}

					cell1 = row.createCell(1);
					if (record.getR34_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR34_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR34_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR34_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR34_VOLUME() != null) {
						cell3.setCellValue(record.getR34_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(34);
					if (row == null) {
						row = sheet.createRow(34);
					}

					cell1 = row.createCell(1);
					if (record.getR35_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR35_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR35_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR35_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR35_VOLUME() != null) {
						cell3.setCellValue(record.getR35_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(35);
					if (row == null) {
						row = sheet.createRow(35);
					}

					cell1 = row.createCell(1);
					if (record.getR36_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR36_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR36_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR36_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR36_VOLUME() != null) {
						cell3.setCellValue(record.getR36_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(36);
					if (row == null) {
						row = sheet.createRow(36);
					}

					cell1 = row.createCell(1);
					if (record.getR37_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR37_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR37_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR37_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR37_VOLUME() != null) {
						cell3.setCellValue(record.getR37_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(37);
					if (row == null) {
						row = sheet.createRow(37);
					}

					cell1 = row.createCell(1);
					if (record.getR38_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR38_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR38_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR38_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR38_VOLUME() != null) {
						cell3.setCellValue(record.getR38_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(38);
					if (row == null) {
						row = sheet.createRow(38);
					}

					cell1 = row.createCell(1);
					if (record.getR39_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR39_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR39_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR39_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR39_VOLUME() != null) {
						cell3.setCellValue(record.getR39_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(39);
					if (row == null) {
						row = sheet.createRow(39);
					}

					cell1 = row.createCell(1);
					if (record.getR40_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR40_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR40_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR40_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR40_VOLUME() != null) {
						cell3.setCellValue(record.getR40_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(40);
					if (row == null) {
						row = sheet.createRow(40);
					}

					cell1 = row.createCell(1);
					if (record.getR41_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR41_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR41_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR41_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR41_VOLUME() != null) {
						cell3.setCellValue(record.getR41_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

				}

				workbook.setForceFormulaRecalculation(true);
			} else {

			}

			// Write the final workbook content to the in-memory stream.
			workbook.write(out);

			logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());

			// audit service archival summary format

			ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
			if (attrs != null) {
				HttpServletRequest request = attrs.getRequest();
				String userid = (String) request.getSession().getAttribute("USERID");
				auditService.createBusinessAudit(userid, "DOWNLOAD", "M_INT_RATES ARCHIVAL SUMMARY", null,
						"BRRS_M_INT_RATES_ARCHIVALTABLE_SUMMARY");
			}

			return out.toByteArray();
		}

	}

	// Archival Email Excel
	public byte[] BRRS_M_INT_RATESARCHIVALEmailExcel(String filename, String reportId, String fromdate, String todate,
			String currency, String dtltype, String type, BigDecimal version) throws Exception {

		logger.info("Service: Starting Archival Email Excel generation process in memory.");

		List<M_INT_RATES_Archival_Summary_Entity> dataList = getArchivalSummaryByDateAndVersion(
				dateformat.parse(todate), version);

		if (dataList.isEmpty()) {
			logger.warn("Service: No data found for BRRS_M_INT_RATES report. Returning empty result.");
			return new byte[0];
		}

		String templateDir = env.getProperty("output.exportpathtemp");
		String templateFileName = filename;
		System.out.println(filename);
		Path templatePath = Paths.get(templateDir, templateFileName);
		System.out.println(templatePath);

		logger.info("Service: Attempting to load template from path: {}", templatePath.toAbsolutePath());

		if (!Files.exists(templatePath)) {
			// This specific exception will be caught by the controller.
			throw new FileNotFoundException("Template file not found at: " + templatePath.toAbsolutePath());
		}
		if (!Files.isReadable(templatePath)) {
			// A specific exception for permission errors.
			throw new SecurityException(
					"Template file exists but is not readable (check permissions): " + templatePath.toAbsolutePath());
		}

		// This try-with-resources block is perfect. It guarantees all resources are
		// closed automatically.
		try (InputStream templateInputStream = Files.newInputStream(templatePath);
				Workbook workbook = WorkbookFactory.create(templateInputStream);
				ByteArrayOutputStream out = new ByteArrayOutputStream()) {

			Sheet sheet = workbook.getSheetAt(0);

			// --- Style Definitions ---
			CreationHelper createHelper = workbook.getCreationHelper();

			CellStyle dateStyle = workbook.createCellStyle();
			dateStyle.setDataFormat(createHelper.createDataFormat().getFormat("dd-MM-yyyy"));
			dateStyle.setBorderBottom(BorderStyle.THIN);
			dateStyle.setBorderTop(BorderStyle.THIN);
			dateStyle.setBorderLeft(BorderStyle.THIN);
			dateStyle.setBorderRight(BorderStyle.THIN);

			CellStyle textStyle = workbook.createCellStyle();
			textStyle.setBorderBottom(BorderStyle.THIN);
			textStyle.setBorderTop(BorderStyle.THIN);
			textStyle.setBorderLeft(BorderStyle.THIN);
			textStyle.setBorderRight(BorderStyle.THIN);

			// Create the font
			Font font = workbook.createFont();
			font.setFontHeightInPoints((short) 8); // size 8
			font.setFontName("Arial");

			CellStyle numberStyle = workbook.createCellStyle();
			// numberStyle.setDataFormat(createHelper.createDataFormat().getFormat("0.000"));
			numberStyle.setBorderBottom(BorderStyle.THIN);
			numberStyle.setBorderTop(BorderStyle.THIN);
			numberStyle.setBorderLeft(BorderStyle.THIN);
			numberStyle.setBorderRight(BorderStyle.THIN);
			numberStyle.setFont(font);
			// --- End of Style Definitions ---

			int startRow = 5;

			if (!dataList.isEmpty()) {
				for (int i = 0; i < dataList.size(); i++) {
					M_INT_RATES_Archival_Summary_Entity record = dataList.get(i);
					System.out.println("rownumber=" + startRow + i);
					Row row = sheet.getRow(startRow + i);
					if (row == null) {
						row = sheet.createRow(startRow + i);
					}

					// row6
					// Column B
					Cell cellBdate = row.createCell(2);
					if (record.getReport_date() != null) {
						cellBdate.setCellValue(record.getReport_date());
						cellBdate.setCellStyle(dateStyle);
					} else {
						cellBdate.setCellValue("");
						cellBdate.setCellStyle(textStyle);
					}

					// ROW 11
					row = sheet.getRow(10);

					Cell cell1 = row.createCell(1);
					if (record.getR11_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR11_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					Cell cell2 = row.createCell(2);
					if (record.getR11_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR11_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(11);
					if (row == null) {
						row = sheet.createRow(11);
					}

					cell1 = row.createCell(1);
					if (record.getR12_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR12_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR12_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR12_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(12);
					if (row == null) {
						row = sheet.createRow(12);
					}

					cell1 = row.createCell(1);
					if (record.getR13_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR13_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR13_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR13_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(13);
					if (row == null) {
						row = sheet.createRow(13);
					}

					cell1 = row.createCell(1);
					if (record.getR14_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR14_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR14_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR14_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(14);
					if (row == null) {
						row = sheet.createRow(14);
					}

					cell1 = row.createCell(1);
					if (record.getR15_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR15_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR15_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR15_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(15);
					if (row == null) {
						row = sheet.createRow(15);
					}

					cell1 = row.createCell(1);
					if (record.getR16_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR16_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR16_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR16_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(16);
					if (row == null) {
						row = sheet.createRow(16);
					}

					cell1 = row.createCell(1);
					if (record.getR17_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR17_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR17_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR17_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(17);
					if (row == null) {
						row = sheet.createRow(17);
					}

					cell1 = row.createCell(1);
					if (record.getR18_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR18_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR18_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR18_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(18);
					if (row == null) {
						row = sheet.createRow(18);
					}

					cell1 = row.createCell(1);
					if (record.getR19_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR19_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR19_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR19_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(19);
					if (row == null) {
						row = sheet.createRow(19);
					}

					cell1 = row.createCell(1);
					if (record.getR20_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR20_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR20_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR20_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(20);
					if (row == null) {
						row = sheet.createRow(20);
					}

					cell1 = row.createCell(1);
					if (record.getR21_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR21_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR21_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR21_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(21);
					if (row == null) {
						row = sheet.createRow(21);
					}

					cell1 = row.createCell(1);
					if (record.getR22_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR22_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR22_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR22_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(22);
					if (row == null) {
						row = sheet.createRow(22);
					}

					cell1 = row.createCell(1);
					if (record.getR23_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR23_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR23_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR23_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(23);
					if (row == null) {
						row = sheet.createRow(23);
					}

					cell1 = row.createCell(1);
					if (record.getR31_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR31_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR31_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR31_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(24);
					if (row == null) {
						row = sheet.createRow(24);
					}

					cell1 = row.createCell(1);
					if (record.getR32_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR32_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR32_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR32_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(25);
					if (row == null) {
						row = sheet.createRow(25);
					}

					cell1 = row.createCell(1);
					if (record.getR33_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR33_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR33_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR33_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(26);
					if (row == null) {
						row = sheet.createRow(33);
					}

					cell1 = row.createCell(1);
					if (record.getR34_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR34_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR34_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR34_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(27);
					if (row == null) {
						row = sheet.createRow(27);
					}

					cell1 = row.createCell(1);
					if (record.getR35_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR35_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR35_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR35_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(28);
					if (row == null) {
						row = sheet.createRow(28);
					}

					cell1 = row.createCell(1);
					if (record.getR36_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR36_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR36_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR36_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(29);
					if (row == null) {
						row = sheet.createRow(29);
					}

					cell1 = row.createCell(1);
					if (record.getR37_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR37_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR37_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR37_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(30);
					if (row == null) {
						row = sheet.createRow(30);
					}

					cell1 = row.createCell(1);
					if (record.getR38_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR38_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR38_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR38_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(31);
					if (row == null) {
						row = sheet.createRow(31);
					}

					cell1 = row.createCell(1);
					if (record.getR39_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR39_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR39_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR39_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(32);
					if (row == null) {
						row = sheet.createRow(32);
					}

					cell1 = row.createCell(1);
					if (record.getR40_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR40_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR40_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR40_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(33);
					if (row == null) {
						row = sheet.createRow(33);
					}

					cell1 = row.createCell(1);
					if (record.getR41_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR41_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR41_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR41_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

				}
				workbook.setForceFormulaRecalculation(true);
			} else {

			}

			// Write the final workbook content to the in-memory stream.
			workbook.write(out);

			logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());

			// audit service archival summary email

			ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
			if (attrs != null) {
				HttpServletRequest request = attrs.getRequest();
				String userid = (String) request.getSession().getAttribute("USERID");
				auditService.createBusinessAudit(userid, "DOWNLOAD", "M_INT_RATES EMAIL ARCHIVAL SUMMARY", null,
						"BRRS_M_INT_RATES_ARCHIVALTABLE_SUMMARY");
			}

			return out.toByteArray();
		}
	}

	// Resub Format excel
	public byte[] BRRS_M_INT_RATESResubExcel(String filename, String reportId, String fromdate, String todate,
			String currency, String dtltype, String type, String format, BigDecimal version) throws Exception {

		logger.info("Service: Starting Excel generation process in memory for RESUB (Format) Excel.");

		if ("email".equalsIgnoreCase(format) && version != null) {
			logger.info("Service: Generating RESUB report for version {}", version);

			try {
				// ✅ Redirecting to Resub Excel
				return BRRS_M_INT_RATESEmailResubExcel(filename, reportId, fromdate, todate, currency, dtltype, type,
						version);

			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
		}

		List<M_INT_RATES_RESUB_Summary_Entity> dataList = getResubSummaryByDateAndVersion(dateformat.parse(todate),
				version);

		if (dataList.isEmpty()) {
			logger.warn("Service: No data found for M_INT_RATES report. Returning empty result.");
			return new byte[0];
		}

		String templateDir = env.getProperty("output.exportpathtemp");
		String templateFileName = filename;
		System.out.println(filename);
		Path templatePath = Paths.get(templateDir, templateFileName);
		System.out.println(templatePath);

		logger.info("Service: Attempting to load template from path: {}", templatePath.toAbsolutePath());

		if (!Files.exists(templatePath)) {
			// This specific exception will be caught by the controller.
			throw new FileNotFoundException("Template file not found at: " + templatePath.toAbsolutePath());
		}
		if (!Files.isReadable(templatePath)) {
			// A specific exception for permission errors.
			throw new SecurityException(
					"Template file exists but is not readable (check permissions): " + templatePath.toAbsolutePath());
		}

		// This try-with-resources block is perfect. It guarantees all resources are
		// closed automatically.
		try (InputStream templateInputStream = Files.newInputStream(templatePath);
				Workbook workbook = WorkbookFactory.create(templateInputStream);
				ByteArrayOutputStream out = new ByteArrayOutputStream()) {

			Sheet sheet = workbook.getSheetAt(0);

			// --- Style Definitions ---
			CreationHelper createHelper = workbook.getCreationHelper();

			CellStyle dateStyle = workbook.createCellStyle();
			dateStyle.setDataFormat(createHelper.createDataFormat().getFormat("dd-MM-yyyy"));
			dateStyle.setBorderBottom(BorderStyle.THIN);
			dateStyle.setBorderTop(BorderStyle.THIN);
			dateStyle.setBorderLeft(BorderStyle.THIN);
			dateStyle.setBorderRight(BorderStyle.THIN);

			CellStyle textStyle = workbook.createCellStyle();
			textStyle.setBorderBottom(BorderStyle.THIN);
			textStyle.setBorderTop(BorderStyle.THIN);
			textStyle.setBorderLeft(BorderStyle.THIN);
			textStyle.setBorderRight(BorderStyle.THIN);

			// Create the font
			Font font = workbook.createFont();
			font.setFontHeightInPoints((short) 8); // size 8
			font.setFontName("Arial");

			CellStyle numberStyle = workbook.createCellStyle();
			// numberStyle.setDataFormat(createHelper.createDataFormat().getFormat("0.000"));
			numberStyle.setBorderBottom(BorderStyle.THIN);
			numberStyle.setBorderTop(BorderStyle.THIN);
			numberStyle.setBorderLeft(BorderStyle.THIN);
			numberStyle.setBorderRight(BorderStyle.THIN);
			numberStyle.setFont(font);
			// --- End of Style Definitions ---

			int startRow = 5;

			if (!dataList.isEmpty()) {
				for (int i = 0; i < dataList.size(); i++) {

					M_INT_RATES_RESUB_Summary_Entity record = dataList.get(i);
					System.out.println("rownumber=" + startRow + i);
					System.out.println("rownumber=" + startRow + i);
					Row row = sheet.getRow(startRow + i);
					if (row == null) {
						row = sheet.createRow(startRow + i);
					}
					// row6
					// Column B
					Cell cellBdate = row.createCell(2);
					if (record.getReport_date() != null) {
						cellBdate.setCellValue(record.getReport_date());
						cellBdate.setCellStyle(dateStyle);
					} else {
						cellBdate.setCellValue("");
						cellBdate.setCellStyle(textStyle);
					}

					// ROW 11
					row = sheet.getRow(10);

					Cell cell1 = row.createCell(1);
					if (record.getR11_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR11_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					Cell cell2 = row.createCell(2);
					if (record.getR11_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR11_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					Cell cell3 = row.createCell(3);
					if (record.getR11_VOLUME() != null) {
						cell3.setCellValue(record.getR11_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(11);
					if (row == null) {
						row = sheet.createRow(11);
					}

					cell1 = row.createCell(1);
					if (record.getR12_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR12_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR12_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR12_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR12_VOLUME() != null) {
						cell3.setCellValue(record.getR12_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(12);
					if (row == null) {
						row = sheet.createRow(12);
					}

					cell1 = row.createCell(1);
					if (record.getR13_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR13_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR13_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR13_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR13_VOLUME() != null) {
						cell3.setCellValue(record.getR13_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(13);
					if (row == null) {
						row = sheet.createRow(13);
					}

					cell1 = row.createCell(1);
					if (record.getR14_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR14_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR14_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR14_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR14_VOLUME() != null) {
						cell3.setCellValue(record.getR14_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(14);
					if (row == null) {
						row = sheet.createRow(14);
					}

					cell1 = row.createCell(1);
					if (record.getR15_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR15_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR15_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR15_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR15_VOLUME() != null) {
						cell3.setCellValue(record.getR15_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(15);
					if (row == null) {
						row = sheet.createRow(15);
					}

					cell1 = row.createCell(1);
					if (record.getR16_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR16_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR16_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR16_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR16_VOLUME() != null) {
						cell3.setCellValue(record.getR16_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(16);
					if (row == null) {
						row = sheet.createRow(16);
					}

					cell1 = row.createCell(1);
					if (record.getR17_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR17_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR17_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR17_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR17_VOLUME() != null) {
						cell3.setCellValue(record.getR17_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(17);
					if (row == null) {
						row = sheet.createRow(17);
					}

					cell1 = row.createCell(1);
					if (record.getR18_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR18_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR18_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR18_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR18_VOLUME() != null) {
						cell3.setCellValue(record.getR18_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(18);
					if (row == null) {
						row = sheet.createRow(18);
					}

					cell1 = row.createCell(1);
					if (record.getR19_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR19_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR19_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR19_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR19_VOLUME() != null) {
						cell3.setCellValue(record.getR19_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(19);
					if (row == null) {
						row = sheet.createRow(19);
					}

					cell1 = row.createCell(1);
					if (record.getR20_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR20_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR20_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR20_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR20_VOLUME() != null) {
						cell3.setCellValue(record.getR20_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(20);
					if (row == null) {
						row = sheet.createRow(20);
					}

					cell1 = row.createCell(1);
					if (record.getR21_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR21_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR21_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR21_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR21_VOLUME() != null) {
						cell3.setCellValue(record.getR21_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(21);
					if (row == null) {
						row = sheet.createRow(21);
					}

					cell1 = row.createCell(1);
					if (record.getR22_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR22_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR22_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR22_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR22_VOLUME() != null) {
						cell3.setCellValue(record.getR22_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(22);
					if (row == null) {
						row = sheet.createRow(22);
					}

					cell1 = row.createCell(1);
					if (record.getR23_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR23_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR23_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR23_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR23_VOLUME() != null) {
						cell3.setCellValue(record.getR23_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					/*
					 * // ----------------- R24 ----------------- row = sheet.getRow(23); // R24 =
					 * Excel row 24 (index 23) if (row == null) { row = sheet.createRow(23); }
					 * 
					 * cell1 = row.createCell(1); if (record.getR24_NOMINAL_INTEREST_RATE() != null)
					 * { cell1.setCellValue(record.getR24_NOMINAL_INTEREST_RATE()); // <-- use text
					 * if 200-200 cell1.setCellStyle(textStyle); } else { cell1.setCellValue("");
					 * cell1.setCellStyle(textStyle); }
					 * 
					 * cell2 = row.createCell(2); if (record.getR24_AVG_EFFECTIVE_RATE() != null) {
					 * cell2.setCellValue(record.getR24_AVG_EFFECTIVE_RATE());
					 * cell2.setCellStyle(textStyle); } else { cell2.setCellValue("");
					 * cell2.setCellStyle(textStyle); }
					 */

					row = sheet.getRow(24);
					if (row == null) {
						row = sheet.createRow(24);
					}

					cell1 = row.createCell(1);
					if (record.getR25_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR25_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR25_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR25_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR25_VOLUME() != null) {
						cell3.setCellValue(record.getR25_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(25);
					if (row == null) {
						row = sheet.createRow(25);
					}

					cell1 = row.createCell(1);
					if (record.getR26_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR26_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR26_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR26_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR26_VOLUME() != null) {
						cell3.setCellValue(record.getR26_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(26);
					if (row == null) {
						row = sheet.createRow(26);
					}

					cell1 = row.createCell(1);
					if (record.getR27_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR27_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR27_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR27_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR27_VOLUME() != null) {
						cell3.setCellValue(record.getR27_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(27);
					if (row == null) {
						row = sheet.createRow(27);
					}

					cell1 = row.createCell(1);
					if (record.getR28_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR28_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR28_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR28_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR28_VOLUME() != null) {
						cell3.setCellValue(record.getR28_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(28);
					if (row == null) {
						row = sheet.createRow(28);
					}

					cell1 = row.createCell(1);
					if (record.getR29_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR29_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR29_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR29_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR29_VOLUME() != null) {
						cell3.setCellValue(record.getR29_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(29);
					if (row == null) {
						row = sheet.createRow(29);
					}

					cell1 = row.createCell(1);
					if (record.getR30_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR30_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR30_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR30_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR30_VOLUME() != null) {
						cell3.setCellValue(record.getR30_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(30);
					if (row == null) {
						row = sheet.createRow(30);
					}

					cell1 = row.createCell(1);
					if (record.getR31_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR31_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR31_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR31_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR31_VOLUME() != null) {
						cell3.setCellValue(record.getR31_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(31);
					if (row == null) {
						row = sheet.createRow(31);
					}

					cell1 = row.createCell(1);
					if (record.getR32_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR32_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR32_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR32_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR32_VOLUME() != null) {
						cell3.setCellValue(record.getR32_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(32);
					if (row == null) {
						row = sheet.createRow(32);
					}

					cell1 = row.createCell(1);
					if (record.getR33_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR33_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR33_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR33_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR33_VOLUME() != null) {
						cell3.setCellValue(record.getR33_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(33);
					if (row == null) {
						row = sheet.createRow(33);
					}

					cell1 = row.createCell(1);
					if (record.getR34_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR34_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR34_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR34_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR34_VOLUME() != null) {
						cell3.setCellValue(record.getR34_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(34);
					if (row == null) {
						row = sheet.createRow(34);
					}

					cell1 = row.createCell(1);
					if (record.getR35_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR35_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR35_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR35_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR35_VOLUME() != null) {
						cell3.setCellValue(record.getR35_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(35);
					if (row == null) {
						row = sheet.createRow(35);
					}

					cell1 = row.createCell(1);
					if (record.getR36_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR36_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR36_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR36_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR36_VOLUME() != null) {
						cell3.setCellValue(record.getR36_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(36);
					if (row == null) {
						row = sheet.createRow(36);
					}

					cell1 = row.createCell(1);
					if (record.getR37_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR37_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR37_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR37_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR37_VOLUME() != null) {
						cell3.setCellValue(record.getR37_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(37);
					if (row == null) {
						row = sheet.createRow(37);
					}

					cell1 = row.createCell(1);
					if (record.getR38_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR38_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR38_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR38_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR38_VOLUME() != null) {
						cell3.setCellValue(record.getR38_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(38);
					if (row == null) {
						row = sheet.createRow(38);
					}

					cell1 = row.createCell(1);
					if (record.getR39_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR39_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR39_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR39_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR39_VOLUME() != null) {
						cell3.setCellValue(record.getR39_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(39);
					if (row == null) {
						row = sheet.createRow(39);
					}

					cell1 = row.createCell(1);
					if (record.getR40_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR40_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR40_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR40_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR40_VOLUME() != null) {
						cell3.setCellValue(record.getR40_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

					row = sheet.getRow(40);
					if (row == null) {
						row = sheet.createRow(40);
					}

					cell1 = row.createCell(1);
					if (record.getR41_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR41_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR41_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR41_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					cell3 = row.createCell(3);
					if (record.getR41_VOLUME() != null) {
						cell3.setCellValue(record.getR41_VOLUME().doubleValue());
						cell3.setCellStyle(numberStyle);
					} else {
						cell3.setCellValue("");
						cell3.setCellStyle(textStyle);
					}

				}
				workbook.setForceFormulaRecalculation(true);
			} else {

			}

			// Write the final workbook content to the in-memory stream.
			workbook.write(out);

			logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());

			// audit service summary resub format

			ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
			if (attrs != null) {
				HttpServletRequest request = attrs.getRequest();
				String userid = (String) request.getSession().getAttribute("USERID");
				auditService.createBusinessAudit(userid, "DOWNLOAD", "M_INT_RATES RESUB SUMMARY", null,
						"BRRS_M_INT_RATES_RESUB_SUMMARYTABLE");
			}

			return out.toByteArray();
		}

	}

	// Resub Email Excel
	public byte[] BRRS_M_INT_RATESEmailResubExcel(String filename, String reportId, String fromdate, String todate,
			String currency, String dtltype, String type, BigDecimal version) throws Exception {

		logger.info("Service: Starting Archival Email Excel generation process in memory.");

		List<M_INT_RATES_RESUB_Summary_Entity> dataList = getResubSummaryByDateAndVersion(dateformat.parse(todate),
				version);

		if (dataList.isEmpty()) {
			logger.warn("Service: No data found for BRRS_M_INT_RATES report. Returning empty result.");
			return new byte[0];
		}

		String templateDir = env.getProperty("output.exportpathtemp");
		String templateFileName = filename;
		System.out.println(filename);
		Path templatePath = Paths.get(templateDir, templateFileName);
		System.out.println(templatePath);

		logger.info("Service: Attempting to load template from path: {}", templatePath.toAbsolutePath());

		if (!Files.exists(templatePath)) {
			// This specific exception will be caught by the controller.
			throw new FileNotFoundException("Template file not found at: " + templatePath.toAbsolutePath());
		}
		if (!Files.isReadable(templatePath)) {
			// A specific exception for permission errors.
			throw new SecurityException(
					"Template file exists but is not readable (check permissions): " + templatePath.toAbsolutePath());
		}

		// This try-with-resources block is perfect. It guarantees all resources are
		// closed automatically.
		try (InputStream templateInputStream = Files.newInputStream(templatePath);
				Workbook workbook = WorkbookFactory.create(templateInputStream);
				ByteArrayOutputStream out = new ByteArrayOutputStream()) {

			Sheet sheet = workbook.getSheetAt(0);

			// --- Style Definitions ---
			CreationHelper createHelper = workbook.getCreationHelper();

			CellStyle dateStyle = workbook.createCellStyle();
			dateStyle.setDataFormat(createHelper.createDataFormat().getFormat("dd-MM-yyyy"));
			dateStyle.setBorderBottom(BorderStyle.THIN);
			dateStyle.setBorderTop(BorderStyle.THIN);
			dateStyle.setBorderLeft(BorderStyle.THIN);
			dateStyle.setBorderRight(BorderStyle.THIN);

			CellStyle textStyle = workbook.createCellStyle();
			textStyle.setBorderBottom(BorderStyle.THIN);
			textStyle.setBorderTop(BorderStyle.THIN);
			textStyle.setBorderLeft(BorderStyle.THIN);
			textStyle.setBorderRight(BorderStyle.THIN);

			// Create the font
			Font font = workbook.createFont();
			font.setFontHeightInPoints((short) 8); // size 8
			font.setFontName("Arial");

			CellStyle numberStyle = workbook.createCellStyle();
			// numberStyle.setDataFormat(createHelper.createDataFormat().getFormat("0.000"));
			numberStyle.setBorderBottom(BorderStyle.THIN);
			numberStyle.setBorderTop(BorderStyle.THIN);
			numberStyle.setBorderLeft(BorderStyle.THIN);
			numberStyle.setBorderRight(BorderStyle.THIN);
			numberStyle.setFont(font);
			// --- End of Style Definitions ---

			int startRow = 5;

			if (!dataList.isEmpty()) {
				for (int i = 0; i < dataList.size(); i++) {
					M_INT_RATES_RESUB_Summary_Entity record = dataList.get(i);
					System.out.println("rownumber=" + startRow + i);
					Row row = sheet.getRow(startRow + i);
					if (row == null) {
						row = sheet.createRow(startRow + i);
					}

					// row6
					// Column B
					Cell cellBdate = row.createCell(2);
					if (record.getReport_date() != null) {
						cellBdate.setCellValue(record.getReport_date());
						cellBdate.setCellStyle(dateStyle);
					} else {
						cellBdate.setCellValue("");
						cellBdate.setCellStyle(textStyle);
					}

					// ROW 11
					row = sheet.getRow(10);

					Cell cell1 = row.createCell(1);
					if (record.getR11_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR11_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					Cell cell2 = row.createCell(2);
					if (record.getR11_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR11_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(11);
					if (row == null) {
						row = sheet.createRow(11);
					}

					cell1 = row.createCell(1);
					if (record.getR12_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR12_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR12_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR12_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(12);
					if (row == null) {
						row = sheet.createRow(12);
					}

					cell1 = row.createCell(1);
					if (record.getR13_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR13_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR13_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR13_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(13);
					if (row == null) {
						row = sheet.createRow(13);
					}

					cell1 = row.createCell(1);
					if (record.getR14_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR14_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR14_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR14_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(14);
					if (row == null) {
						row = sheet.createRow(14);
					}

					cell1 = row.createCell(1);
					if (record.getR15_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR15_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR15_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR15_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(15);
					if (row == null) {
						row = sheet.createRow(15);
					}

					cell1 = row.createCell(1);
					if (record.getR16_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR16_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR16_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR16_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(16);
					if (row == null) {
						row = sheet.createRow(16);
					}

					cell1 = row.createCell(1);
					if (record.getR17_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR17_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR17_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR17_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(17);
					if (row == null) {
						row = sheet.createRow(17);
					}

					cell1 = row.createCell(1);
					if (record.getR18_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR18_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR18_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR18_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(18);
					if (row == null) {
						row = sheet.createRow(18);
					}

					cell1 = row.createCell(1);
					if (record.getR19_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR19_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR19_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR19_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(19);
					if (row == null) {
						row = sheet.createRow(19);
					}

					cell1 = row.createCell(1);
					if (record.getR20_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR20_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR20_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR20_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(20);
					if (row == null) {
						row = sheet.createRow(20);
					}

					cell1 = row.createCell(1);
					if (record.getR21_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR21_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR21_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR21_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(21);
					if (row == null) {
						row = sheet.createRow(21);
					}

					cell1 = row.createCell(1);
					if (record.getR22_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR22_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR22_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR22_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(22);
					if (row == null) {
						row = sheet.createRow(22);
					}

					cell1 = row.createCell(1);
					if (record.getR23_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR23_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR23_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR23_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(23);
					if (row == null) {
						row = sheet.createRow(23);
					}

					cell1 = row.createCell(1);
					if (record.getR31_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR31_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR31_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR31_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(24);
					if (row == null) {
						row = sheet.createRow(24);
					}

					cell1 = row.createCell(1);
					if (record.getR32_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR32_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR32_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR32_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(25);
					if (row == null) {
						row = sheet.createRow(25);
					}

					cell1 = row.createCell(1);
					if (record.getR33_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR33_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR33_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR33_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(26);
					if (row == null) {
						row = sheet.createRow(33);
					}

					cell1 = row.createCell(1);
					if (record.getR34_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR34_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR34_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR34_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(27);
					if (row == null) {
						row = sheet.createRow(27);
					}

					cell1 = row.createCell(1);
					if (record.getR35_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR35_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR35_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR35_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(28);
					if (row == null) {
						row = sheet.createRow(28);
					}

					cell1 = row.createCell(1);
					if (record.getR36_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR36_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR36_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR36_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(29);
					if (row == null) {
						row = sheet.createRow(29);
					}

					cell1 = row.createCell(1);
					if (record.getR37_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR37_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR37_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR37_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(30);
					if (row == null) {
						row = sheet.createRow(30);
					}

					cell1 = row.createCell(1);
					if (record.getR38_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR38_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR38_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR38_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(31);
					if (row == null) {
						row = sheet.createRow(31);
					}

					cell1 = row.createCell(1);
					if (record.getR39_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR39_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR39_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR39_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(32);
					if (row == null) {
						row = sheet.createRow(32);
					}

					cell1 = row.createCell(1);
					if (record.getR40_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR40_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR40_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR40_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					row = sheet.getRow(33);
					if (row == null) {
						row = sheet.createRow(33);
					}

					cell1 = row.createCell(1);
					if (record.getR41_NOMINAL_INTEREST_RATE() != null) {
						cell1.setCellValue(record.getR41_NOMINAL_INTEREST_RATE());
						cell1.setCellStyle(textStyle);
					} else {
						cell1.setCellValue("");
						cell1.setCellStyle(textStyle);
					}

					cell2 = row.createCell(2);
					if (record.getR41_AVG_EFFECTIVE_RATE() != null) {
						cell2.setCellValue(record.getR41_AVG_EFFECTIVE_RATE());
						cell2.setCellStyle(textStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

				}
				workbook.setForceFormulaRecalculation(true);
			} else {

			}

			// Write the final workbook content to the in-memory stream.
			workbook.write(out);

			logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());

			// audit service summary resub email

			ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
			if (attrs != null) {
				HttpServletRequest request = attrs.getRequest();
				String userid = (String) request.getSession().getAttribute("USERID");
				auditService.createBusinessAudit(userid, "DOWNLOAD", "M_INT_RATES EMAIL RESUB SUMMARY", null,
						"BRRS_M_INT_RATES_RESUB_SUMMARYTABLE");
			}

			return out.toByteArray();
		}
	}

	// =========================================================
	// Inner entity: M_INT_RATES_Summary_Entity
	// =========================================================
	public static class M_INT_RATES_Summary_Entity {
		private String R11_LENDING;
		private String R11_NOMINAL_INTEREST_RATE;
		private String R11_AVG_EFFECTIVE_RATE;
		private BigDecimal R11_VOLUME;
		private String R12_LENDING;
		private String R12_NOMINAL_INTEREST_RATE;
		private String R12_AVG_EFFECTIVE_RATE;
		private BigDecimal R12_VOLUME;
		private String R13_LENDING;
		private String R13_NOMINAL_INTEREST_RATE;
		private String R13_AVG_EFFECTIVE_RATE;
		private BigDecimal R13_VOLUME;
		private String R14_LENDING;
		private String R14_NOMINAL_INTEREST_RATE;
		private String R14_AVG_EFFECTIVE_RATE;
		private BigDecimal R14_VOLUME;
		private String R15_LENDING;
		private String R15_NOMINAL_INTEREST_RATE;
		private String R15_AVG_EFFECTIVE_RATE;
		private BigDecimal R15_VOLUME;
		private String R16_LENDING;
		private String R16_NOMINAL_INTEREST_RATE;
		private String R16_AVG_EFFECTIVE_RATE;
		private BigDecimal R16_VOLUME;
		private String R17_LENDING;
		private String R17_NOMINAL_INTEREST_RATE;
		private String R17_AVG_EFFECTIVE_RATE;
		private BigDecimal R17_VOLUME;
		private String R18_LENDING;
		private String R18_NOMINAL_INTEREST_RATE;
		private String R18_AVG_EFFECTIVE_RATE;
		private BigDecimal R18_VOLUME;
		private String R19_LENDING;
		private String R19_NOMINAL_INTEREST_RATE;
		private String R19_AVG_EFFECTIVE_RATE;
		private BigDecimal R19_VOLUME;
		private String R20_LENDING;
		private String R20_NOMINAL_INTEREST_RATE;
		private String R20_AVG_EFFECTIVE_RATE;
		private BigDecimal R20_VOLUME;
		private String R21_LENDING;
		private String R21_NOMINAL_INTEREST_RATE;
		private String R21_AVG_EFFECTIVE_RATE;
		private BigDecimal R21_VOLUME;
		private String R22_LENDING;
		private String R22_NOMINAL_INTEREST_RATE;
		private String R22_AVG_EFFECTIVE_RATE;
		private BigDecimal R22_VOLUME;
		private String R23_LENDING;
		private String R23_NOMINAL_INTEREST_RATE;
		private String R23_AVG_EFFECTIVE_RATE;
		private BigDecimal R23_VOLUME;
		private String R24_LENDING;
		private String R24_NOMINAL_INTEREST_RATE;
		private String R24_AVG_EFFECTIVE_RATE;
		private BigDecimal R24_VOLUME;
		private String R25_LENDING;
		private String R25_NOMINAL_INTEREST_RATE;
		private String R25_AVG_EFFECTIVE_RATE;
		private BigDecimal R25_VOLUME;
		private String R26_LENDING;
		private String R26_NOMINAL_INTEREST_RATE;
		private String R26_AVG_EFFECTIVE_RATE;
		private BigDecimal R26_VOLUME;
		private String R27_LENDING;
		private String R27_NOMINAL_INTEREST_RATE;
		private String R27_AVG_EFFECTIVE_RATE;
		private BigDecimal R27_VOLUME;
		private String R28_LENDING;
		private String R28_NOMINAL_INTEREST_RATE;
		private String R28_AVG_EFFECTIVE_RATE;
		private BigDecimal R28_VOLUME;
		private String R29_LENDING;
		private String R29_NOMINAL_INTEREST_RATE;
		private String R29_AVG_EFFECTIVE_RATE;
		private BigDecimal R29_VOLUME;
		private String R30_LENDING;
		private String R30_NOMINAL_INTEREST_RATE;
		private String R30_AVG_EFFECTIVE_RATE;
		private BigDecimal R30_VOLUME;
		private String R31_LENDING;
		private String R31_NOMINAL_INTEREST_RATE;
		private String R31_AVG_EFFECTIVE_RATE;
		private BigDecimal R31_VOLUME;
		private String R32_LENDING;
		private String R32_NOMINAL_INTEREST_RATE;
		private String R32_AVG_EFFECTIVE_RATE;
		private BigDecimal R32_VOLUME;
		private String R33_LENDING;
		private String R33_NOMINAL_INTEREST_RATE;
		private String R33_AVG_EFFECTIVE_RATE;
		private BigDecimal R33_VOLUME;
		private String R34_LENDING;
		private String R34_NOMINAL_INTEREST_RATE;
		private String R34_AVG_EFFECTIVE_RATE;
		private BigDecimal R34_VOLUME;
		private String R35_LENDING;
		private String R35_NOMINAL_INTEREST_RATE;
		private String R35_AVG_EFFECTIVE_RATE;
		private BigDecimal R35_VOLUME;
		private String R36_LENDING;
		private String R36_NOMINAL_INTEREST_RATE;
		private String R36_AVG_EFFECTIVE_RATE;
		private BigDecimal R36_VOLUME;
		private String R37_LENDING;
		private String R37_NOMINAL_INTEREST_RATE;
		private String R37_AVG_EFFECTIVE_RATE;
		private BigDecimal R37_VOLUME;
		private String R38_LENDING;
		private String R38_NOMINAL_INTEREST_RATE;
		private String R38_AVG_EFFECTIVE_RATE;
		private BigDecimal R38_VOLUME;
		private String R39_LENDING;
		private String R39_NOMINAL_INTEREST_RATE;
		private String R39_AVG_EFFECTIVE_RATE;
		private BigDecimal R39_VOLUME;
		private String R40_LENDING;
		private String R40_NOMINAL_INTEREST_RATE;
		private String R40_AVG_EFFECTIVE_RATE;
		private BigDecimal R40_VOLUME;
		private String R41_LENDING;
		private String R41_NOMINAL_INTEREST_RATE;
		private String R41_AVG_EFFECTIVE_RATE;
		private BigDecimal R41_VOLUME;
		private String R42_LENDING;
		private String R42_NOMINAL_INTEREST_RATE;
		private String R42_AVG_EFFECTIVE_RATE;
		private BigDecimal R42_VOLUME;

		private Date reportDate;
		private BigDecimal reportVersion;
		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		public String getR11_LENDING() {
			return R11_LENDING;
		}

		public void setR11_LENDING(String r11_LENDING) {
			R11_LENDING = r11_LENDING;
		}

		public String getR11_NOMINAL_INTEREST_RATE() {
			return R11_NOMINAL_INTEREST_RATE;
		}

		public void setR11_NOMINAL_INTEREST_RATE(String r11_NOMINAL_INTEREST_RATE) {
			R11_NOMINAL_INTEREST_RATE = r11_NOMINAL_INTEREST_RATE;
		}

		public String getR11_AVG_EFFECTIVE_RATE() {
			return R11_AVG_EFFECTIVE_RATE;
		}

		public void setR11_AVG_EFFECTIVE_RATE(String r11_AVG_EFFECTIVE_RATE) {
			R11_AVG_EFFECTIVE_RATE = r11_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR11_VOLUME() {
			return R11_VOLUME;
		}

		public void setR11_VOLUME(BigDecimal r11_VOLUME) {
			R11_VOLUME = r11_VOLUME;
		}

		public String getR12_LENDING() {
			return R12_LENDING;
		}

		public void setR12_LENDING(String r12_LENDING) {
			R12_LENDING = r12_LENDING;
		}

		public String getR12_NOMINAL_INTEREST_RATE() {
			return R12_NOMINAL_INTEREST_RATE;
		}

		public void setR12_NOMINAL_INTEREST_RATE(String r12_NOMINAL_INTEREST_RATE) {
			R12_NOMINAL_INTEREST_RATE = r12_NOMINAL_INTEREST_RATE;
		}

		public String getR12_AVG_EFFECTIVE_RATE() {
			return R12_AVG_EFFECTIVE_RATE;
		}

		public void setR12_AVG_EFFECTIVE_RATE(String r12_AVG_EFFECTIVE_RATE) {
			R12_AVG_EFFECTIVE_RATE = r12_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR12_VOLUME() {
			return R12_VOLUME;
		}

		public void setR12_VOLUME(BigDecimal r12_VOLUME) {
			R12_VOLUME = r12_VOLUME;
		}

		public String getR13_LENDING() {
			return R13_LENDING;
		}

		public void setR13_LENDING(String r13_LENDING) {
			R13_LENDING = r13_LENDING;
		}

		public String getR13_NOMINAL_INTEREST_RATE() {
			return R13_NOMINAL_INTEREST_RATE;
		}

		public void setR13_NOMINAL_INTEREST_RATE(String r13_NOMINAL_INTEREST_RATE) {
			R13_NOMINAL_INTEREST_RATE = r13_NOMINAL_INTEREST_RATE;
		}

		public String getR13_AVG_EFFECTIVE_RATE() {
			return R13_AVG_EFFECTIVE_RATE;
		}

		public void setR13_AVG_EFFECTIVE_RATE(String r13_AVG_EFFECTIVE_RATE) {
			R13_AVG_EFFECTIVE_RATE = r13_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR13_VOLUME() {
			return R13_VOLUME;
		}

		public void setR13_VOLUME(BigDecimal r13_VOLUME) {
			R13_VOLUME = r13_VOLUME;
		}

		public String getR14_LENDING() {
			return R14_LENDING;
		}

		public void setR14_LENDING(String r14_LENDING) {
			R14_LENDING = r14_LENDING;
		}

		public String getR14_NOMINAL_INTEREST_RATE() {
			return R14_NOMINAL_INTEREST_RATE;
		}

		public void setR14_NOMINAL_INTEREST_RATE(String r14_NOMINAL_INTEREST_RATE) {
			R14_NOMINAL_INTEREST_RATE = r14_NOMINAL_INTEREST_RATE;
		}

		public String getR14_AVG_EFFECTIVE_RATE() {
			return R14_AVG_EFFECTIVE_RATE;
		}

		public void setR14_AVG_EFFECTIVE_RATE(String r14_AVG_EFFECTIVE_RATE) {
			R14_AVG_EFFECTIVE_RATE = r14_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR14_VOLUME() {
			return R14_VOLUME;
		}

		public void setR14_VOLUME(BigDecimal r14_VOLUME) {
			R14_VOLUME = r14_VOLUME;
		}

		public String getR15_LENDING() {
			return R15_LENDING;
		}

		public void setR15_LENDING(String r15_LENDING) {
			R15_LENDING = r15_LENDING;
		}

		public String getR15_NOMINAL_INTEREST_RATE() {
			return R15_NOMINAL_INTEREST_RATE;
		}

		public void setR15_NOMINAL_INTEREST_RATE(String r15_NOMINAL_INTEREST_RATE) {
			R15_NOMINAL_INTEREST_RATE = r15_NOMINAL_INTEREST_RATE;
		}

		public String getR15_AVG_EFFECTIVE_RATE() {
			return R15_AVG_EFFECTIVE_RATE;
		}

		public void setR15_AVG_EFFECTIVE_RATE(String r15_AVG_EFFECTIVE_RATE) {
			R15_AVG_EFFECTIVE_RATE = r15_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR15_VOLUME() {
			return R15_VOLUME;
		}

		public void setR15_VOLUME(BigDecimal r15_VOLUME) {
			R15_VOLUME = r15_VOLUME;
		}

		public String getR16_LENDING() {
			return R16_LENDING;
		}

		public void setR16_LENDING(String r16_LENDING) {
			R16_LENDING = r16_LENDING;
		}

		public String getR16_NOMINAL_INTEREST_RATE() {
			return R16_NOMINAL_INTEREST_RATE;
		}

		public void setR16_NOMINAL_INTEREST_RATE(String r16_NOMINAL_INTEREST_RATE) {
			R16_NOMINAL_INTEREST_RATE = r16_NOMINAL_INTEREST_RATE;
		}

		public String getR16_AVG_EFFECTIVE_RATE() {
			return R16_AVG_EFFECTIVE_RATE;
		}

		public void setR16_AVG_EFFECTIVE_RATE(String r16_AVG_EFFECTIVE_RATE) {
			R16_AVG_EFFECTIVE_RATE = r16_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR16_VOLUME() {
			return R16_VOLUME;
		}

		public void setR16_VOLUME(BigDecimal r16_VOLUME) {
			R16_VOLUME = r16_VOLUME;
		}

		public String getR17_LENDING() {
			return R17_LENDING;
		}

		public void setR17_LENDING(String r17_LENDING) {
			R17_LENDING = r17_LENDING;
		}

		public String getR17_NOMINAL_INTEREST_RATE() {
			return R17_NOMINAL_INTEREST_RATE;
		}

		public void setR17_NOMINAL_INTEREST_RATE(String r17_NOMINAL_INTEREST_RATE) {
			R17_NOMINAL_INTEREST_RATE = r17_NOMINAL_INTEREST_RATE;
		}

		public String getR17_AVG_EFFECTIVE_RATE() {
			return R17_AVG_EFFECTIVE_RATE;
		}

		public void setR17_AVG_EFFECTIVE_RATE(String r17_AVG_EFFECTIVE_RATE) {
			R17_AVG_EFFECTIVE_RATE = r17_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR17_VOLUME() {
			return R17_VOLUME;
		}

		public void setR17_VOLUME(BigDecimal r17_VOLUME) {
			R17_VOLUME = r17_VOLUME;
		}

		public String getR18_LENDING() {
			return R18_LENDING;
		}

		public void setR18_LENDING(String r18_LENDING) {
			R18_LENDING = r18_LENDING;
		}

		public String getR18_NOMINAL_INTEREST_RATE() {
			return R18_NOMINAL_INTEREST_RATE;
		}

		public void setR18_NOMINAL_INTEREST_RATE(String r18_NOMINAL_INTEREST_RATE) {
			R18_NOMINAL_INTEREST_RATE = r18_NOMINAL_INTEREST_RATE;
		}

		public String getR18_AVG_EFFECTIVE_RATE() {
			return R18_AVG_EFFECTIVE_RATE;
		}

		public void setR18_AVG_EFFECTIVE_RATE(String r18_AVG_EFFECTIVE_RATE) {
			R18_AVG_EFFECTIVE_RATE = r18_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR18_VOLUME() {
			return R18_VOLUME;
		}

		public void setR18_VOLUME(BigDecimal r18_VOLUME) {
			R18_VOLUME = r18_VOLUME;
		}

		public String getR19_LENDING() {
			return R19_LENDING;
		}

		public void setR19_LENDING(String r19_LENDING) {
			R19_LENDING = r19_LENDING;
		}

		public String getR19_NOMINAL_INTEREST_RATE() {
			return R19_NOMINAL_INTEREST_RATE;
		}

		public void setR19_NOMINAL_INTEREST_RATE(String r19_NOMINAL_INTEREST_RATE) {
			R19_NOMINAL_INTEREST_RATE = r19_NOMINAL_INTEREST_RATE;
		}

		public String getR19_AVG_EFFECTIVE_RATE() {
			return R19_AVG_EFFECTIVE_RATE;
		}

		public void setR19_AVG_EFFECTIVE_RATE(String r19_AVG_EFFECTIVE_RATE) {
			R19_AVG_EFFECTIVE_RATE = r19_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR19_VOLUME() {
			return R19_VOLUME;
		}

		public void setR19_VOLUME(BigDecimal r19_VOLUME) {
			R19_VOLUME = r19_VOLUME;
		}

		public String getR20_LENDING() {
			return R20_LENDING;
		}

		public void setR20_LENDING(String r20_LENDING) {
			R20_LENDING = r20_LENDING;
		}

		public String getR20_NOMINAL_INTEREST_RATE() {
			return R20_NOMINAL_INTEREST_RATE;
		}

		public void setR20_NOMINAL_INTEREST_RATE(String r20_NOMINAL_INTEREST_RATE) {
			R20_NOMINAL_INTEREST_RATE = r20_NOMINAL_INTEREST_RATE;
		}

		public String getR20_AVG_EFFECTIVE_RATE() {
			return R20_AVG_EFFECTIVE_RATE;
		}

		public void setR20_AVG_EFFECTIVE_RATE(String r20_AVG_EFFECTIVE_RATE) {
			R20_AVG_EFFECTIVE_RATE = r20_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR20_VOLUME() {
			return R20_VOLUME;
		}

		public void setR20_VOLUME(BigDecimal r20_VOLUME) {
			R20_VOLUME = r20_VOLUME;
		}

		public String getR21_LENDING() {
			return R21_LENDING;
		}

		public void setR21_LENDING(String r21_LENDING) {
			R21_LENDING = r21_LENDING;
		}

		public String getR21_NOMINAL_INTEREST_RATE() {
			return R21_NOMINAL_INTEREST_RATE;
		}

		public void setR21_NOMINAL_INTEREST_RATE(String r21_NOMINAL_INTEREST_RATE) {
			R21_NOMINAL_INTEREST_RATE = r21_NOMINAL_INTEREST_RATE;
		}

		public String getR21_AVG_EFFECTIVE_RATE() {
			return R21_AVG_EFFECTIVE_RATE;
		}

		public void setR21_AVG_EFFECTIVE_RATE(String r21_AVG_EFFECTIVE_RATE) {
			R21_AVG_EFFECTIVE_RATE = r21_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR21_VOLUME() {
			return R21_VOLUME;
		}

		public void setR21_VOLUME(BigDecimal r21_VOLUME) {
			R21_VOLUME = r21_VOLUME;
		}

		public String getR22_LENDING() {
			return R22_LENDING;
		}

		public void setR22_LENDING(String r22_LENDING) {
			R22_LENDING = r22_LENDING;
		}

		public String getR22_NOMINAL_INTEREST_RATE() {
			return R22_NOMINAL_INTEREST_RATE;
		}

		public void setR22_NOMINAL_INTEREST_RATE(String r22_NOMINAL_INTEREST_RATE) {
			R22_NOMINAL_INTEREST_RATE = r22_NOMINAL_INTEREST_RATE;
		}

		public String getR22_AVG_EFFECTIVE_RATE() {
			return R22_AVG_EFFECTIVE_RATE;
		}

		public void setR22_AVG_EFFECTIVE_RATE(String r22_AVG_EFFECTIVE_RATE) {
			R22_AVG_EFFECTIVE_RATE = r22_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR22_VOLUME() {
			return R22_VOLUME;
		}

		public void setR22_VOLUME(BigDecimal r22_VOLUME) {
			R22_VOLUME = r22_VOLUME;
		}

		public String getR23_LENDING() {
			return R23_LENDING;
		}

		public void setR23_LENDING(String r23_LENDING) {
			R23_LENDING = r23_LENDING;
		}

		public String getR23_NOMINAL_INTEREST_RATE() {
			return R23_NOMINAL_INTEREST_RATE;
		}

		public void setR23_NOMINAL_INTEREST_RATE(String r23_NOMINAL_INTEREST_RATE) {
			R23_NOMINAL_INTEREST_RATE = r23_NOMINAL_INTEREST_RATE;
		}

		public String getR23_AVG_EFFECTIVE_RATE() {
			return R23_AVG_EFFECTIVE_RATE;
		}

		public void setR23_AVG_EFFECTIVE_RATE(String r23_AVG_EFFECTIVE_RATE) {
			R23_AVG_EFFECTIVE_RATE = r23_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR23_VOLUME() {
			return R23_VOLUME;
		}

		public void setR23_VOLUME(BigDecimal r23_VOLUME) {
			R23_VOLUME = r23_VOLUME;
		}

		public String getR24_LENDING() {
			return R24_LENDING;
		}

		public void setR24_LENDING(String r24_LENDING) {
			R24_LENDING = r24_LENDING;
		}

		public String getR24_NOMINAL_INTEREST_RATE() {
			return R24_NOMINAL_INTEREST_RATE;
		}

		public void setR24_NOMINAL_INTEREST_RATE(String r24_NOMINAL_INTEREST_RATE) {
			R24_NOMINAL_INTEREST_RATE = r24_NOMINAL_INTEREST_RATE;
		}

		public String getR24_AVG_EFFECTIVE_RATE() {
			return R24_AVG_EFFECTIVE_RATE;
		}

		public void setR24_AVG_EFFECTIVE_RATE(String r24_AVG_EFFECTIVE_RATE) {
			R24_AVG_EFFECTIVE_RATE = r24_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR24_VOLUME() {
			return R24_VOLUME;
		}

		public void setR24_VOLUME(BigDecimal r24_VOLUME) {
			R24_VOLUME = r24_VOLUME;
		}

		public String getR25_LENDING() {
			return R25_LENDING;
		}

		public void setR25_LENDING(String r25_LENDING) {
			R25_LENDING = r25_LENDING;
		}

		public String getR25_NOMINAL_INTEREST_RATE() {
			return R25_NOMINAL_INTEREST_RATE;
		}

		public void setR25_NOMINAL_INTEREST_RATE(String r25_NOMINAL_INTEREST_RATE) {
			R25_NOMINAL_INTEREST_RATE = r25_NOMINAL_INTEREST_RATE;
		}

		public String getR25_AVG_EFFECTIVE_RATE() {
			return R25_AVG_EFFECTIVE_RATE;
		}

		public void setR25_AVG_EFFECTIVE_RATE(String r25_AVG_EFFECTIVE_RATE) {
			R25_AVG_EFFECTIVE_RATE = r25_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR25_VOLUME() {
			return R25_VOLUME;
		}

		public void setR25_VOLUME(BigDecimal r25_VOLUME) {
			R25_VOLUME = r25_VOLUME;
		}

		public String getR26_LENDING() {
			return R26_LENDING;
		}

		public void setR26_LENDING(String r26_LENDING) {
			R26_LENDING = r26_LENDING;
		}

		public String getR26_NOMINAL_INTEREST_RATE() {
			return R26_NOMINAL_INTEREST_RATE;
		}

		public void setR26_NOMINAL_INTEREST_RATE(String r26_NOMINAL_INTEREST_RATE) {
			R26_NOMINAL_INTEREST_RATE = r26_NOMINAL_INTEREST_RATE;
		}

		public String getR26_AVG_EFFECTIVE_RATE() {
			return R26_AVG_EFFECTIVE_RATE;
		}

		public void setR26_AVG_EFFECTIVE_RATE(String r26_AVG_EFFECTIVE_RATE) {
			R26_AVG_EFFECTIVE_RATE = r26_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR26_VOLUME() {
			return R26_VOLUME;
		}

		public void setR26_VOLUME(BigDecimal r26_VOLUME) {
			R26_VOLUME = r26_VOLUME;
		}

		public String getR27_LENDING() {
			return R27_LENDING;
		}

		public void setR27_LENDING(String r27_LENDING) {
			R27_LENDING = r27_LENDING;
		}

		public String getR27_NOMINAL_INTEREST_RATE() {
			return R27_NOMINAL_INTEREST_RATE;
		}

		public void setR27_NOMINAL_INTEREST_RATE(String r27_NOMINAL_INTEREST_RATE) {
			R27_NOMINAL_INTEREST_RATE = r27_NOMINAL_INTEREST_RATE;
		}

		public String getR27_AVG_EFFECTIVE_RATE() {
			return R27_AVG_EFFECTIVE_RATE;
		}

		public void setR27_AVG_EFFECTIVE_RATE(String r27_AVG_EFFECTIVE_RATE) {
			R27_AVG_EFFECTIVE_RATE = r27_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR27_VOLUME() {
			return R27_VOLUME;
		}

		public void setR27_VOLUME(BigDecimal r27_VOLUME) {
			R27_VOLUME = r27_VOLUME;
		}

		public String getR28_LENDING() {
			return R28_LENDING;
		}

		public void setR28_LENDING(String r28_LENDING) {
			R28_LENDING = r28_LENDING;
		}

		public String getR28_NOMINAL_INTEREST_RATE() {
			return R28_NOMINAL_INTEREST_RATE;
		}

		public void setR28_NOMINAL_INTEREST_RATE(String r28_NOMINAL_INTEREST_RATE) {
			R28_NOMINAL_INTEREST_RATE = r28_NOMINAL_INTEREST_RATE;
		}

		public String getR28_AVG_EFFECTIVE_RATE() {
			return R28_AVG_EFFECTIVE_RATE;
		}

		public void setR28_AVG_EFFECTIVE_RATE(String r28_AVG_EFFECTIVE_RATE) {
			R28_AVG_EFFECTIVE_RATE = r28_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR28_VOLUME() {
			return R28_VOLUME;
		}

		public void setR28_VOLUME(BigDecimal r28_VOLUME) {
			R28_VOLUME = r28_VOLUME;
		}

		public String getR29_LENDING() {
			return R29_LENDING;
		}

		public void setR29_LENDING(String r29_LENDING) {
			R29_LENDING = r29_LENDING;
		}

		public String getR29_NOMINAL_INTEREST_RATE() {
			return R29_NOMINAL_INTEREST_RATE;
		}

		public void setR29_NOMINAL_INTEREST_RATE(String r29_NOMINAL_INTEREST_RATE) {
			R29_NOMINAL_INTEREST_RATE = r29_NOMINAL_INTEREST_RATE;
		}

		public String getR29_AVG_EFFECTIVE_RATE() {
			return R29_AVG_EFFECTIVE_RATE;
		}

		public void setR29_AVG_EFFECTIVE_RATE(String r29_AVG_EFFECTIVE_RATE) {
			R29_AVG_EFFECTIVE_RATE = r29_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR29_VOLUME() {
			return R29_VOLUME;
		}

		public void setR29_VOLUME(BigDecimal r29_VOLUME) {
			R29_VOLUME = r29_VOLUME;
		}

		public String getR30_LENDING() {
			return R30_LENDING;
		}

		public void setR30_LENDING(String r30_LENDING) {
			R30_LENDING = r30_LENDING;
		}

		public String getR30_NOMINAL_INTEREST_RATE() {
			return R30_NOMINAL_INTEREST_RATE;
		}

		public void setR30_NOMINAL_INTEREST_RATE(String r30_NOMINAL_INTEREST_RATE) {
			R30_NOMINAL_INTEREST_RATE = r30_NOMINAL_INTEREST_RATE;
		}

		public String getR30_AVG_EFFECTIVE_RATE() {
			return R30_AVG_EFFECTIVE_RATE;
		}

		public void setR30_AVG_EFFECTIVE_RATE(String r30_AVG_EFFECTIVE_RATE) {
			R30_AVG_EFFECTIVE_RATE = r30_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR30_VOLUME() {
			return R30_VOLUME;
		}

		public void setR30_VOLUME(BigDecimal r30_VOLUME) {
			R30_VOLUME = r30_VOLUME;
		}

		public String getR31_LENDING() {
			return R31_LENDING;
		}

		public void setR31_LENDING(String r31_LENDING) {
			R31_LENDING = r31_LENDING;
		}

		public String getR31_NOMINAL_INTEREST_RATE() {
			return R31_NOMINAL_INTEREST_RATE;
		}

		public void setR31_NOMINAL_INTEREST_RATE(String r31_NOMINAL_INTEREST_RATE) {
			R31_NOMINAL_INTEREST_RATE = r31_NOMINAL_INTEREST_RATE;
		}

		public String getR31_AVG_EFFECTIVE_RATE() {
			return R31_AVG_EFFECTIVE_RATE;
		}

		public void setR31_AVG_EFFECTIVE_RATE(String r31_AVG_EFFECTIVE_RATE) {
			R31_AVG_EFFECTIVE_RATE = r31_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR31_VOLUME() {
			return R31_VOLUME;
		}

		public void setR31_VOLUME(BigDecimal r31_VOLUME) {
			R31_VOLUME = r31_VOLUME;
		}

		public String getR32_LENDING() {
			return R32_LENDING;
		}

		public void setR32_LENDING(String r32_LENDING) {
			R32_LENDING = r32_LENDING;
		}

		public String getR32_NOMINAL_INTEREST_RATE() {
			return R32_NOMINAL_INTEREST_RATE;
		}

		public void setR32_NOMINAL_INTEREST_RATE(String r32_NOMINAL_INTEREST_RATE) {
			R32_NOMINAL_INTEREST_RATE = r32_NOMINAL_INTEREST_RATE;
		}

		public String getR32_AVG_EFFECTIVE_RATE() {
			return R32_AVG_EFFECTIVE_RATE;
		}

		public void setR32_AVG_EFFECTIVE_RATE(String r32_AVG_EFFECTIVE_RATE) {
			R32_AVG_EFFECTIVE_RATE = r32_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR32_VOLUME() {
			return R32_VOLUME;
		}

		public void setR32_VOLUME(BigDecimal r32_VOLUME) {
			R32_VOLUME = r32_VOLUME;
		}

		public String getR33_LENDING() {
			return R33_LENDING;
		}

		public void setR33_LENDING(String r33_LENDING) {
			R33_LENDING = r33_LENDING;
		}

		public String getR33_NOMINAL_INTEREST_RATE() {
			return R33_NOMINAL_INTEREST_RATE;
		}

		public void setR33_NOMINAL_INTEREST_RATE(String r33_NOMINAL_INTEREST_RATE) {
			R33_NOMINAL_INTEREST_RATE = r33_NOMINAL_INTEREST_RATE;
		}

		public String getR33_AVG_EFFECTIVE_RATE() {
			return R33_AVG_EFFECTIVE_RATE;
		}

		public void setR33_AVG_EFFECTIVE_RATE(String r33_AVG_EFFECTIVE_RATE) {
			R33_AVG_EFFECTIVE_RATE = r33_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR33_VOLUME() {
			return R33_VOLUME;
		}

		public void setR33_VOLUME(BigDecimal r33_VOLUME) {
			R33_VOLUME = r33_VOLUME;
		}

		public String getR34_LENDING() {
			return R34_LENDING;
		}

		public void setR34_LENDING(String r34_LENDING) {
			R34_LENDING = r34_LENDING;
		}

		public String getR34_NOMINAL_INTEREST_RATE() {
			return R34_NOMINAL_INTEREST_RATE;
		}

		public void setR34_NOMINAL_INTEREST_RATE(String r34_NOMINAL_INTEREST_RATE) {
			R34_NOMINAL_INTEREST_RATE = r34_NOMINAL_INTEREST_RATE;
		}

		public String getR34_AVG_EFFECTIVE_RATE() {
			return R34_AVG_EFFECTIVE_RATE;
		}

		public void setR34_AVG_EFFECTIVE_RATE(String r34_AVG_EFFECTIVE_RATE) {
			R34_AVG_EFFECTIVE_RATE = r34_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR34_VOLUME() {
			return R34_VOLUME;
		}

		public void setR34_VOLUME(BigDecimal r34_VOLUME) {
			R34_VOLUME = r34_VOLUME;
		}

		public String getR35_LENDING() {
			return R35_LENDING;
		}

		public void setR35_LENDING(String r35_LENDING) {
			R35_LENDING = r35_LENDING;
		}

		public String getR35_NOMINAL_INTEREST_RATE() {
			return R35_NOMINAL_INTEREST_RATE;
		}

		public void setR35_NOMINAL_INTEREST_RATE(String r35_NOMINAL_INTEREST_RATE) {
			R35_NOMINAL_INTEREST_RATE = r35_NOMINAL_INTEREST_RATE;
		}

		public String getR35_AVG_EFFECTIVE_RATE() {
			return R35_AVG_EFFECTIVE_RATE;
		}

		public void setR35_AVG_EFFECTIVE_RATE(String r35_AVG_EFFECTIVE_RATE) {
			R35_AVG_EFFECTIVE_RATE = r35_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR35_VOLUME() {
			return R35_VOLUME;
		}

		public void setR35_VOLUME(BigDecimal r35_VOLUME) {
			R35_VOLUME = r35_VOLUME;
		}

		public String getR36_LENDING() {
			return R36_LENDING;
		}

		public void setR36_LENDING(String r36_LENDING) {
			R36_LENDING = r36_LENDING;
		}

		public String getR36_NOMINAL_INTEREST_RATE() {
			return R36_NOMINAL_INTEREST_RATE;
		}

		public void setR36_NOMINAL_INTEREST_RATE(String r36_NOMINAL_INTEREST_RATE) {
			R36_NOMINAL_INTEREST_RATE = r36_NOMINAL_INTEREST_RATE;
		}

		public String getR36_AVG_EFFECTIVE_RATE() {
			return R36_AVG_EFFECTIVE_RATE;
		}

		public void setR36_AVG_EFFECTIVE_RATE(String r36_AVG_EFFECTIVE_RATE) {
			R36_AVG_EFFECTIVE_RATE = r36_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR36_VOLUME() {
			return R36_VOLUME;
		}

		public void setR36_VOLUME(BigDecimal r36_VOLUME) {
			R36_VOLUME = r36_VOLUME;
		}

		public String getR37_LENDING() {
			return R37_LENDING;
		}

		public void setR37_LENDING(String r37_LENDING) {
			R37_LENDING = r37_LENDING;
		}

		public String getR37_NOMINAL_INTEREST_RATE() {
			return R37_NOMINAL_INTEREST_RATE;
		}

		public void setR37_NOMINAL_INTEREST_RATE(String r37_NOMINAL_INTEREST_RATE) {
			R37_NOMINAL_INTEREST_RATE = r37_NOMINAL_INTEREST_RATE;
		}

		public String getR37_AVG_EFFECTIVE_RATE() {
			return R37_AVG_EFFECTIVE_RATE;
		}

		public void setR37_AVG_EFFECTIVE_RATE(String r37_AVG_EFFECTIVE_RATE) {
			R37_AVG_EFFECTIVE_RATE = r37_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR37_VOLUME() {
			return R37_VOLUME;
		}

		public void setR37_VOLUME(BigDecimal r37_VOLUME) {
			R37_VOLUME = r37_VOLUME;
		}

		public String getR38_LENDING() {
			return R38_LENDING;
		}

		public void setR38_LENDING(String r38_LENDING) {
			R38_LENDING = r38_LENDING;
		}

		public String getR38_NOMINAL_INTEREST_RATE() {
			return R38_NOMINAL_INTEREST_RATE;
		}

		public void setR38_NOMINAL_INTEREST_RATE(String r38_NOMINAL_INTEREST_RATE) {
			R38_NOMINAL_INTEREST_RATE = r38_NOMINAL_INTEREST_RATE;
		}

		public String getR38_AVG_EFFECTIVE_RATE() {
			return R38_AVG_EFFECTIVE_RATE;
		}

		public void setR38_AVG_EFFECTIVE_RATE(String r38_AVG_EFFECTIVE_RATE) {
			R38_AVG_EFFECTIVE_RATE = r38_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR38_VOLUME() {
			return R38_VOLUME;
		}

		public void setR38_VOLUME(BigDecimal r38_VOLUME) {
			R38_VOLUME = r38_VOLUME;
		}

		public String getR39_LENDING() {
			return R39_LENDING;
		}

		public void setR39_LENDING(String r39_LENDING) {
			R39_LENDING = r39_LENDING;
		}

		public String getR39_NOMINAL_INTEREST_RATE() {
			return R39_NOMINAL_INTEREST_RATE;
		}

		public void setR39_NOMINAL_INTEREST_RATE(String r39_NOMINAL_INTEREST_RATE) {
			R39_NOMINAL_INTEREST_RATE = r39_NOMINAL_INTEREST_RATE;
		}

		public String getR39_AVG_EFFECTIVE_RATE() {
			return R39_AVG_EFFECTIVE_RATE;
		}

		public void setR39_AVG_EFFECTIVE_RATE(String r39_AVG_EFFECTIVE_RATE) {
			R39_AVG_EFFECTIVE_RATE = r39_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR39_VOLUME() {
			return R39_VOLUME;
		}

		public void setR39_VOLUME(BigDecimal r39_VOLUME) {
			R39_VOLUME = r39_VOLUME;
		}

		public String getR40_LENDING() {
			return R40_LENDING;
		}

		public void setR40_LENDING(String r40_LENDING) {
			R40_LENDING = r40_LENDING;
		}

		public String getR40_NOMINAL_INTEREST_RATE() {
			return R40_NOMINAL_INTEREST_RATE;
		}

		public void setR40_NOMINAL_INTEREST_RATE(String r40_NOMINAL_INTEREST_RATE) {
			R40_NOMINAL_INTEREST_RATE = r40_NOMINAL_INTEREST_RATE;
		}

		public String getR40_AVG_EFFECTIVE_RATE() {
			return R40_AVG_EFFECTIVE_RATE;
		}

		public void setR40_AVG_EFFECTIVE_RATE(String r40_AVG_EFFECTIVE_RATE) {
			R40_AVG_EFFECTIVE_RATE = r40_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR40_VOLUME() {
			return R40_VOLUME;
		}

		public void setR40_VOLUME(BigDecimal r40_VOLUME) {
			R40_VOLUME = r40_VOLUME;
		}

		public String getR41_LENDING() {
			return R41_LENDING;
		}

		public void setR41_LENDING(String r41_LENDING) {
			R41_LENDING = r41_LENDING;
		}

		public String getR41_NOMINAL_INTEREST_RATE() {
			return R41_NOMINAL_INTEREST_RATE;
		}

		public void setR41_NOMINAL_INTEREST_RATE(String r41_NOMINAL_INTEREST_RATE) {
			R41_NOMINAL_INTEREST_RATE = r41_NOMINAL_INTEREST_RATE;
		}

		public String getR41_AVG_EFFECTIVE_RATE() {
			return R41_AVG_EFFECTIVE_RATE;
		}

		public void setR41_AVG_EFFECTIVE_RATE(String r41_AVG_EFFECTIVE_RATE) {
			R41_AVG_EFFECTIVE_RATE = r41_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR41_VOLUME() {
			return R41_VOLUME;
		}

		public void setR41_VOLUME(BigDecimal r41_VOLUME) {
			R41_VOLUME = r41_VOLUME;
		}

		public String getR42_LENDING() {
			return R42_LENDING;
		}

		public void setR42_LENDING(String r42_LENDING) {
			R42_LENDING = r42_LENDING;
		}

		public String getR42_NOMINAL_INTEREST_RATE() {
			return R42_NOMINAL_INTEREST_RATE;
		}

		public void setR42_NOMINAL_INTEREST_RATE(String r42_NOMINAL_INTEREST_RATE) {
			R42_NOMINAL_INTEREST_RATE = r42_NOMINAL_INTEREST_RATE;
		}

		public String getR42_AVG_EFFECTIVE_RATE() {
			return R42_AVG_EFFECTIVE_RATE;
		}

		public void setR42_AVG_EFFECTIVE_RATE(String r42_AVG_EFFECTIVE_RATE) {
			R42_AVG_EFFECTIVE_RATE = r42_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR42_VOLUME() {
			return R42_VOLUME;
		}

		public void setR42_VOLUME(BigDecimal r42_VOLUME) {
			R42_VOLUME = r42_VOLUME;
		}

		public Date getReportDate() {
			return reportDate;
		}

		public void setReportDate(Date reportDate) {
			this.reportDate = reportDate;
		}

		public BigDecimal getReportVersion() {
			return reportVersion;
		}

		public void setReportVersion(BigDecimal reportVersion) {
			this.reportVersion = reportVersion;
		}

		public String getReport_frequency() {
			return report_frequency;
		}

		public void setReport_frequency(String report_frequency) {
			this.report_frequency = report_frequency;
		}

		public String getReport_code() {
			return report_code;
		}

		public void setReport_code(String report_code) {
			this.report_code = report_code;
		}

		public String getReport_desc() {
			return report_desc;
		}

		public void setReport_desc(String report_desc) {
			this.report_desc = report_desc;
		}

		public String getEntity_flg() {
			return entity_flg;
		}

		public void setEntity_flg(String entity_flg) {
			this.entity_flg = entity_flg;
		}

		public String getModify_flg() {
			return modify_flg;
		}

		public void setModify_flg(String modify_flg) {
			this.modify_flg = modify_flg;
		}

		public String getDel_flg() {
			return del_flg;
		}

		public void setDel_flg(String del_flg) {
			this.del_flg = del_flg;
		}
	}

	// =========================================================
	// Inner entity: M_INT_RATES_Detail_Entity
	// =========================================================
	public static class M_INT_RATES_Detail_Entity {
		private String R11_LENDING;
		private String R11_NOMINAL_INTEREST_RATE;
		private String R11_AVG_EFFECTIVE_RATE;
		private BigDecimal R11_VOLUME;
		private String R12_LENDING;
		private String R12_NOMINAL_INTEREST_RATE;
		private String R12_AVG_EFFECTIVE_RATE;
		private BigDecimal R12_VOLUME;
		private String R13_LENDING;
		private String R13_NOMINAL_INTEREST_RATE;
		private String R13_AVG_EFFECTIVE_RATE;
		private BigDecimal R13_VOLUME;
		private String R14_LENDING;
		private String R14_NOMINAL_INTEREST_RATE;
		private String R14_AVG_EFFECTIVE_RATE;
		private BigDecimal R14_VOLUME;
		private String R15_LENDING;
		private String R15_NOMINAL_INTEREST_RATE;
		private String R15_AVG_EFFECTIVE_RATE;
		private BigDecimal R15_VOLUME;
		private String R16_LENDING;
		private String R16_NOMINAL_INTEREST_RATE;
		private String R16_AVG_EFFECTIVE_RATE;
		private BigDecimal R16_VOLUME;
		private String R17_LENDING;
		private String R17_NOMINAL_INTEREST_RATE;
		private String R17_AVG_EFFECTIVE_RATE;
		private BigDecimal R17_VOLUME;
		private String R18_LENDING;
		private String R18_NOMINAL_INTEREST_RATE;
		private String R18_AVG_EFFECTIVE_RATE;
		private BigDecimal R18_VOLUME;
		private String R19_LENDING;
		private String R19_NOMINAL_INTEREST_RATE;
		private String R19_AVG_EFFECTIVE_RATE;
		private BigDecimal R19_VOLUME;
		private String R20_LENDING;
		private String R20_NOMINAL_INTEREST_RATE;
		private String R20_AVG_EFFECTIVE_RATE;
		private BigDecimal R20_VOLUME;
		private String R21_LENDING;
		private String R21_NOMINAL_INTEREST_RATE;
		private String R21_AVG_EFFECTIVE_RATE;
		private BigDecimal R21_VOLUME;
		private String R22_LENDING;
		private String R22_NOMINAL_INTEREST_RATE;
		private String R22_AVG_EFFECTIVE_RATE;
		private BigDecimal R22_VOLUME;
		private String R23_LENDING;
		private String R23_NOMINAL_INTEREST_RATE;
		private String R23_AVG_EFFECTIVE_RATE;
		private BigDecimal R23_VOLUME;
		private String R24_LENDING;
		private String R24_NOMINAL_INTEREST_RATE;
		private String R24_AVG_EFFECTIVE_RATE;
		private BigDecimal R24_VOLUME;
		private String R25_LENDING;
		private String R25_NOMINAL_INTEREST_RATE;
		private String R25_AVG_EFFECTIVE_RATE;
		private BigDecimal R25_VOLUME;
		private String R26_LENDING;
		private String R26_NOMINAL_INTEREST_RATE;
		private String R26_AVG_EFFECTIVE_RATE;
		private BigDecimal R26_VOLUME;
		private String R27_LENDING;
		private String R27_NOMINAL_INTEREST_RATE;
		private String R27_AVG_EFFECTIVE_RATE;
		private BigDecimal R27_VOLUME;
		private String R28_LENDING;
		private String R28_NOMINAL_INTEREST_RATE;
		private String R28_AVG_EFFECTIVE_RATE;
		private BigDecimal R28_VOLUME;
		private String R29_LENDING;
		private String R29_NOMINAL_INTEREST_RATE;
		private String R29_AVG_EFFECTIVE_RATE;
		private BigDecimal R29_VOLUME;
		private String R30_LENDING;
		private String R30_NOMINAL_INTEREST_RATE;
		private String R30_AVG_EFFECTIVE_RATE;
		private BigDecimal R30_VOLUME;
		private String R31_LENDING;
		private String R31_NOMINAL_INTEREST_RATE;
		private String R31_AVG_EFFECTIVE_RATE;
		private BigDecimal R31_VOLUME;
		private String R32_LENDING;
		private String R32_NOMINAL_INTEREST_RATE;
		private String R32_AVG_EFFECTIVE_RATE;
		private BigDecimal R32_VOLUME;
		private String R33_LENDING;
		private String R33_NOMINAL_INTEREST_RATE;
		private String R33_AVG_EFFECTIVE_RATE;
		private BigDecimal R33_VOLUME;
		private String R34_LENDING;
		private String R34_NOMINAL_INTEREST_RATE;
		private String R34_AVG_EFFECTIVE_RATE;
		private BigDecimal R34_VOLUME;
		private String R35_LENDING;
		private String R35_NOMINAL_INTEREST_RATE;
		private String R35_AVG_EFFECTIVE_RATE;
		private BigDecimal R35_VOLUME;
		private String R36_LENDING;
		private String R36_NOMINAL_INTEREST_RATE;
		private String R36_AVG_EFFECTIVE_RATE;
		private BigDecimal R36_VOLUME;
		private String R37_LENDING;
		private String R37_NOMINAL_INTEREST_RATE;
		private String R37_AVG_EFFECTIVE_RATE;
		private BigDecimal R37_VOLUME;
		private String R38_LENDING;
		private String R38_NOMINAL_INTEREST_RATE;
		private String R38_AVG_EFFECTIVE_RATE;
		private BigDecimal R38_VOLUME;
		private String R39_LENDING;
		private String R39_NOMINAL_INTEREST_RATE;
		private String R39_AVG_EFFECTIVE_RATE;
		private BigDecimal R39_VOLUME;
		private String R40_LENDING;
		private String R40_NOMINAL_INTEREST_RATE;
		private String R40_AVG_EFFECTIVE_RATE;
		private BigDecimal R40_VOLUME;
		private String R41_LENDING;
		private String R41_NOMINAL_INTEREST_RATE;
		private String R41_AVG_EFFECTIVE_RATE;
		private BigDecimal R41_VOLUME;
		private String R42_LENDING;
		private String R42_NOMINAL_INTEREST_RATE;
		private String R42_AVG_EFFECTIVE_RATE;
		private BigDecimal R42_VOLUME;

		private Date report_date;
		private BigDecimal report_version;
		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		public String getR11_LENDING() {
			return R11_LENDING;
		}

		public void setR11_LENDING(String r11_LENDING) {
			R11_LENDING = r11_LENDING;
		}

		public String getR11_NOMINAL_INTEREST_RATE() {
			return R11_NOMINAL_INTEREST_RATE;
		}

		public void setR11_NOMINAL_INTEREST_RATE(String r11_NOMINAL_INTEREST_RATE) {
			R11_NOMINAL_INTEREST_RATE = r11_NOMINAL_INTEREST_RATE;
		}

		public String getR11_AVG_EFFECTIVE_RATE() {
			return R11_AVG_EFFECTIVE_RATE;
		}

		public void setR11_AVG_EFFECTIVE_RATE(String r11_AVG_EFFECTIVE_RATE) {
			R11_AVG_EFFECTIVE_RATE = r11_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR11_VOLUME() {
			return R11_VOLUME;
		}

		public void setR11_VOLUME(BigDecimal r11_VOLUME) {
			R11_VOLUME = r11_VOLUME;
		}

		public String getR12_LENDING() {
			return R12_LENDING;
		}

		public void setR12_LENDING(String r12_LENDING) {
			R12_LENDING = r12_LENDING;
		}

		public String getR12_NOMINAL_INTEREST_RATE() {
			return R12_NOMINAL_INTEREST_RATE;
		}

		public void setR12_NOMINAL_INTEREST_RATE(String r12_NOMINAL_INTEREST_RATE) {
			R12_NOMINAL_INTEREST_RATE = r12_NOMINAL_INTEREST_RATE;
		}

		public String getR12_AVG_EFFECTIVE_RATE() {
			return R12_AVG_EFFECTIVE_RATE;
		}

		public void setR12_AVG_EFFECTIVE_RATE(String r12_AVG_EFFECTIVE_RATE) {
			R12_AVG_EFFECTIVE_RATE = r12_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR12_VOLUME() {
			return R12_VOLUME;
		}

		public void setR12_VOLUME(BigDecimal r12_VOLUME) {
			R12_VOLUME = r12_VOLUME;
		}

		public String getR13_LENDING() {
			return R13_LENDING;
		}

		public void setR13_LENDING(String r13_LENDING) {
			R13_LENDING = r13_LENDING;
		}

		public String getR13_NOMINAL_INTEREST_RATE() {
			return R13_NOMINAL_INTEREST_RATE;
		}

		public void setR13_NOMINAL_INTEREST_RATE(String r13_NOMINAL_INTEREST_RATE) {
			R13_NOMINAL_INTEREST_RATE = r13_NOMINAL_INTEREST_RATE;
		}

		public String getR13_AVG_EFFECTIVE_RATE() {
			return R13_AVG_EFFECTIVE_RATE;
		}

		public void setR13_AVG_EFFECTIVE_RATE(String r13_AVG_EFFECTIVE_RATE) {
			R13_AVG_EFFECTIVE_RATE = r13_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR13_VOLUME() {
			return R13_VOLUME;
		}

		public void setR13_VOLUME(BigDecimal r13_VOLUME) {
			R13_VOLUME = r13_VOLUME;
		}

		public String getR14_LENDING() {
			return R14_LENDING;
		}

		public void setR14_LENDING(String r14_LENDING) {
			R14_LENDING = r14_LENDING;
		}

		public String getR14_NOMINAL_INTEREST_RATE() {
			return R14_NOMINAL_INTEREST_RATE;
		}

		public void setR14_NOMINAL_INTEREST_RATE(String r14_NOMINAL_INTEREST_RATE) {
			R14_NOMINAL_INTEREST_RATE = r14_NOMINAL_INTEREST_RATE;
		}

		public String getR14_AVG_EFFECTIVE_RATE() {
			return R14_AVG_EFFECTIVE_RATE;
		}

		public void setR14_AVG_EFFECTIVE_RATE(String r14_AVG_EFFECTIVE_RATE) {
			R14_AVG_EFFECTIVE_RATE = r14_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR14_VOLUME() {
			return R14_VOLUME;
		}

		public void setR14_VOLUME(BigDecimal r14_VOLUME) {
			R14_VOLUME = r14_VOLUME;
		}

		public String getR15_LENDING() {
			return R15_LENDING;
		}

		public void setR15_LENDING(String r15_LENDING) {
			R15_LENDING = r15_LENDING;
		}

		public String getR15_NOMINAL_INTEREST_RATE() {
			return R15_NOMINAL_INTEREST_RATE;
		}

		public void setR15_NOMINAL_INTEREST_RATE(String r15_NOMINAL_INTEREST_RATE) {
			R15_NOMINAL_INTEREST_RATE = r15_NOMINAL_INTEREST_RATE;
		}

		public String getR15_AVG_EFFECTIVE_RATE() {
			return R15_AVG_EFFECTIVE_RATE;
		}

		public void setR15_AVG_EFFECTIVE_RATE(String r15_AVG_EFFECTIVE_RATE) {
			R15_AVG_EFFECTIVE_RATE = r15_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR15_VOLUME() {
			return R15_VOLUME;
		}

		public void setR15_VOLUME(BigDecimal r15_VOLUME) {
			R15_VOLUME = r15_VOLUME;
		}

		public String getR16_LENDING() {
			return R16_LENDING;
		}

		public void setR16_LENDING(String r16_LENDING) {
			R16_LENDING = r16_LENDING;
		}

		public String getR16_NOMINAL_INTEREST_RATE() {
			return R16_NOMINAL_INTEREST_RATE;
		}

		public void setR16_NOMINAL_INTEREST_RATE(String r16_NOMINAL_INTEREST_RATE) {
			R16_NOMINAL_INTEREST_RATE = r16_NOMINAL_INTEREST_RATE;
		}

		public String getR16_AVG_EFFECTIVE_RATE() {
			return R16_AVG_EFFECTIVE_RATE;
		}

		public void setR16_AVG_EFFECTIVE_RATE(String r16_AVG_EFFECTIVE_RATE) {
			R16_AVG_EFFECTIVE_RATE = r16_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR16_VOLUME() {
			return R16_VOLUME;
		}

		public void setR16_VOLUME(BigDecimal r16_VOLUME) {
			R16_VOLUME = r16_VOLUME;
		}

		public String getR17_LENDING() {
			return R17_LENDING;
		}

		public void setR17_LENDING(String r17_LENDING) {
			R17_LENDING = r17_LENDING;
		}

		public String getR17_NOMINAL_INTEREST_RATE() {
			return R17_NOMINAL_INTEREST_RATE;
		}

		public void setR17_NOMINAL_INTEREST_RATE(String r17_NOMINAL_INTEREST_RATE) {
			R17_NOMINAL_INTEREST_RATE = r17_NOMINAL_INTEREST_RATE;
		}

		public String getR17_AVG_EFFECTIVE_RATE() {
			return R17_AVG_EFFECTIVE_RATE;
		}

		public void setR17_AVG_EFFECTIVE_RATE(String r17_AVG_EFFECTIVE_RATE) {
			R17_AVG_EFFECTIVE_RATE = r17_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR17_VOLUME() {
			return R17_VOLUME;
		}

		public void setR17_VOLUME(BigDecimal r17_VOLUME) {
			R17_VOLUME = r17_VOLUME;
		}

		public String getR18_LENDING() {
			return R18_LENDING;
		}

		public void setR18_LENDING(String r18_LENDING) {
			R18_LENDING = r18_LENDING;
		}

		public String getR18_NOMINAL_INTEREST_RATE() {
			return R18_NOMINAL_INTEREST_RATE;
		}

		public void setR18_NOMINAL_INTEREST_RATE(String r18_NOMINAL_INTEREST_RATE) {
			R18_NOMINAL_INTEREST_RATE = r18_NOMINAL_INTEREST_RATE;
		}

		public String getR18_AVG_EFFECTIVE_RATE() {
			return R18_AVG_EFFECTIVE_RATE;
		}

		public void setR18_AVG_EFFECTIVE_RATE(String r18_AVG_EFFECTIVE_RATE) {
			R18_AVG_EFFECTIVE_RATE = r18_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR18_VOLUME() {
			return R18_VOLUME;
		}

		public void setR18_VOLUME(BigDecimal r18_VOLUME) {
			R18_VOLUME = r18_VOLUME;
		}

		public String getR19_LENDING() {
			return R19_LENDING;
		}

		public void setR19_LENDING(String r19_LENDING) {
			R19_LENDING = r19_LENDING;
		}

		public String getR19_NOMINAL_INTEREST_RATE() {
			return R19_NOMINAL_INTEREST_RATE;
		}

		public void setR19_NOMINAL_INTEREST_RATE(String r19_NOMINAL_INTEREST_RATE) {
			R19_NOMINAL_INTEREST_RATE = r19_NOMINAL_INTEREST_RATE;
		}

		public String getR19_AVG_EFFECTIVE_RATE() {
			return R19_AVG_EFFECTIVE_RATE;
		}

		public void setR19_AVG_EFFECTIVE_RATE(String r19_AVG_EFFECTIVE_RATE) {
			R19_AVG_EFFECTIVE_RATE = r19_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR19_VOLUME() {
			return R19_VOLUME;
		}

		public void setR19_VOLUME(BigDecimal r19_VOLUME) {
			R19_VOLUME = r19_VOLUME;
		}

		public String getR20_LENDING() {
			return R20_LENDING;
		}

		public void setR20_LENDING(String r20_LENDING) {
			R20_LENDING = r20_LENDING;
		}

		public String getR20_NOMINAL_INTEREST_RATE() {
			return R20_NOMINAL_INTEREST_RATE;
		}

		public void setR20_NOMINAL_INTEREST_RATE(String r20_NOMINAL_INTEREST_RATE) {
			R20_NOMINAL_INTEREST_RATE = r20_NOMINAL_INTEREST_RATE;
		}

		public String getR20_AVG_EFFECTIVE_RATE() {
			return R20_AVG_EFFECTIVE_RATE;
		}

		public void setR20_AVG_EFFECTIVE_RATE(String r20_AVG_EFFECTIVE_RATE) {
			R20_AVG_EFFECTIVE_RATE = r20_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR20_VOLUME() {
			return R20_VOLUME;
		}

		public void setR20_VOLUME(BigDecimal r20_VOLUME) {
			R20_VOLUME = r20_VOLUME;
		}

		public String getR21_LENDING() {
			return R21_LENDING;
		}

		public void setR21_LENDING(String r21_LENDING) {
			R21_LENDING = r21_LENDING;
		}

		public String getR21_NOMINAL_INTEREST_RATE() {
			return R21_NOMINAL_INTEREST_RATE;
		}

		public void setR21_NOMINAL_INTEREST_RATE(String r21_NOMINAL_INTEREST_RATE) {
			R21_NOMINAL_INTEREST_RATE = r21_NOMINAL_INTEREST_RATE;
		}

		public String getR21_AVG_EFFECTIVE_RATE() {
			return R21_AVG_EFFECTIVE_RATE;
		}

		public void setR21_AVG_EFFECTIVE_RATE(String r21_AVG_EFFECTIVE_RATE) {
			R21_AVG_EFFECTIVE_RATE = r21_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR21_VOLUME() {
			return R21_VOLUME;
		}

		public void setR21_VOLUME(BigDecimal r21_VOLUME) {
			R21_VOLUME = r21_VOLUME;
		}

		public String getR22_LENDING() {
			return R22_LENDING;
		}

		public void setR22_LENDING(String r22_LENDING) {
			R22_LENDING = r22_LENDING;
		}

		public String getR22_NOMINAL_INTEREST_RATE() {
			return R22_NOMINAL_INTEREST_RATE;
		}

		public void setR22_NOMINAL_INTEREST_RATE(String r22_NOMINAL_INTEREST_RATE) {
			R22_NOMINAL_INTEREST_RATE = r22_NOMINAL_INTEREST_RATE;
		}

		public String getR22_AVG_EFFECTIVE_RATE() {
			return R22_AVG_EFFECTIVE_RATE;
		}

		public void setR22_AVG_EFFECTIVE_RATE(String r22_AVG_EFFECTIVE_RATE) {
			R22_AVG_EFFECTIVE_RATE = r22_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR22_VOLUME() {
			return R22_VOLUME;
		}

		public void setR22_VOLUME(BigDecimal r22_VOLUME) {
			R22_VOLUME = r22_VOLUME;
		}

		public String getR23_LENDING() {
			return R23_LENDING;
		}

		public void setR23_LENDING(String r23_LENDING) {
			R23_LENDING = r23_LENDING;
		}

		public String getR23_NOMINAL_INTEREST_RATE() {
			return R23_NOMINAL_INTEREST_RATE;
		}

		public void setR23_NOMINAL_INTEREST_RATE(String r23_NOMINAL_INTEREST_RATE) {
			R23_NOMINAL_INTEREST_RATE = r23_NOMINAL_INTEREST_RATE;
		}

		public String getR23_AVG_EFFECTIVE_RATE() {
			return R23_AVG_EFFECTIVE_RATE;
		}

		public void setR23_AVG_EFFECTIVE_RATE(String r23_AVG_EFFECTIVE_RATE) {
			R23_AVG_EFFECTIVE_RATE = r23_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR23_VOLUME() {
			return R23_VOLUME;
		}

		public void setR23_VOLUME(BigDecimal r23_VOLUME) {
			R23_VOLUME = r23_VOLUME;
		}

		public String getR24_LENDING() {
			return R24_LENDING;
		}

		public void setR24_LENDING(String r24_LENDING) {
			R24_LENDING = r24_LENDING;
		}

		public String getR24_NOMINAL_INTEREST_RATE() {
			return R24_NOMINAL_INTEREST_RATE;
		}

		public void setR24_NOMINAL_INTEREST_RATE(String r24_NOMINAL_INTEREST_RATE) {
			R24_NOMINAL_INTEREST_RATE = r24_NOMINAL_INTEREST_RATE;
		}

		public String getR24_AVG_EFFECTIVE_RATE() {
			return R24_AVG_EFFECTIVE_RATE;
		}

		public void setR24_AVG_EFFECTIVE_RATE(String r24_AVG_EFFECTIVE_RATE) {
			R24_AVG_EFFECTIVE_RATE = r24_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR24_VOLUME() {
			return R24_VOLUME;
		}

		public void setR24_VOLUME(BigDecimal r24_VOLUME) {
			R24_VOLUME = r24_VOLUME;
		}

		public String getR25_LENDING() {
			return R25_LENDING;
		}

		public void setR25_LENDING(String r25_LENDING) {
			R25_LENDING = r25_LENDING;
		}

		public String getR25_NOMINAL_INTEREST_RATE() {
			return R25_NOMINAL_INTEREST_RATE;
		}

		public void setR25_NOMINAL_INTEREST_RATE(String r25_NOMINAL_INTEREST_RATE) {
			R25_NOMINAL_INTEREST_RATE = r25_NOMINAL_INTEREST_RATE;
		}

		public String getR25_AVG_EFFECTIVE_RATE() {
			return R25_AVG_EFFECTIVE_RATE;
		}

		public void setR25_AVG_EFFECTIVE_RATE(String r25_AVG_EFFECTIVE_RATE) {
			R25_AVG_EFFECTIVE_RATE = r25_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR25_VOLUME() {
			return R25_VOLUME;
		}

		public void setR25_VOLUME(BigDecimal r25_VOLUME) {
			R25_VOLUME = r25_VOLUME;
		}

		public String getR26_LENDING() {
			return R26_LENDING;
		}

		public void setR26_LENDING(String r26_LENDING) {
			R26_LENDING = r26_LENDING;
		}

		public String getR26_NOMINAL_INTEREST_RATE() {
			return R26_NOMINAL_INTEREST_RATE;
		}

		public void setR26_NOMINAL_INTEREST_RATE(String r26_NOMINAL_INTEREST_RATE) {
			R26_NOMINAL_INTEREST_RATE = r26_NOMINAL_INTEREST_RATE;
		}

		public String getR26_AVG_EFFECTIVE_RATE() {
			return R26_AVG_EFFECTIVE_RATE;
		}

		public void setR26_AVG_EFFECTIVE_RATE(String r26_AVG_EFFECTIVE_RATE) {
			R26_AVG_EFFECTIVE_RATE = r26_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR26_VOLUME() {
			return R26_VOLUME;
		}

		public void setR26_VOLUME(BigDecimal r26_VOLUME) {
			R26_VOLUME = r26_VOLUME;
		}

		public String getR27_LENDING() {
			return R27_LENDING;
		}

		public void setR27_LENDING(String r27_LENDING) {
			R27_LENDING = r27_LENDING;
		}

		public String getR27_NOMINAL_INTEREST_RATE() {
			return R27_NOMINAL_INTEREST_RATE;
		}

		public void setR27_NOMINAL_INTEREST_RATE(String r27_NOMINAL_INTEREST_RATE) {
			R27_NOMINAL_INTEREST_RATE = r27_NOMINAL_INTEREST_RATE;
		}

		public String getR27_AVG_EFFECTIVE_RATE() {
			return R27_AVG_EFFECTIVE_RATE;
		}

		public void setR27_AVG_EFFECTIVE_RATE(String r27_AVG_EFFECTIVE_RATE) {
			R27_AVG_EFFECTIVE_RATE = r27_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR27_VOLUME() {
			return R27_VOLUME;
		}

		public void setR27_VOLUME(BigDecimal r27_VOLUME) {
			R27_VOLUME = r27_VOLUME;
		}

		public String getR28_LENDING() {
			return R28_LENDING;
		}

		public void setR28_LENDING(String r28_LENDING) {
			R28_LENDING = r28_LENDING;
		}

		public String getR28_NOMINAL_INTEREST_RATE() {
			return R28_NOMINAL_INTEREST_RATE;
		}

		public void setR28_NOMINAL_INTEREST_RATE(String r28_NOMINAL_INTEREST_RATE) {
			R28_NOMINAL_INTEREST_RATE = r28_NOMINAL_INTEREST_RATE;
		}

		public String getR28_AVG_EFFECTIVE_RATE() {
			return R28_AVG_EFFECTIVE_RATE;
		}

		public void setR28_AVG_EFFECTIVE_RATE(String r28_AVG_EFFECTIVE_RATE) {
			R28_AVG_EFFECTIVE_RATE = r28_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR28_VOLUME() {
			return R28_VOLUME;
		}

		public void setR28_VOLUME(BigDecimal r28_VOLUME) {
			R28_VOLUME = r28_VOLUME;
		}

		public String getR29_LENDING() {
			return R29_LENDING;
		}

		public void setR29_LENDING(String r29_LENDING) {
			R29_LENDING = r29_LENDING;
		}

		public String getR29_NOMINAL_INTEREST_RATE() {
			return R29_NOMINAL_INTEREST_RATE;
		}

		public void setR29_NOMINAL_INTEREST_RATE(String r29_NOMINAL_INTEREST_RATE) {
			R29_NOMINAL_INTEREST_RATE = r29_NOMINAL_INTEREST_RATE;
		}

		public String getR29_AVG_EFFECTIVE_RATE() {
			return R29_AVG_EFFECTIVE_RATE;
		}

		public void setR29_AVG_EFFECTIVE_RATE(String r29_AVG_EFFECTIVE_RATE) {
			R29_AVG_EFFECTIVE_RATE = r29_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR29_VOLUME() {
			return R29_VOLUME;
		}

		public void setR29_VOLUME(BigDecimal r29_VOLUME) {
			R29_VOLUME = r29_VOLUME;
		}

		public String getR30_LENDING() {
			return R30_LENDING;
		}

		public void setR30_LENDING(String r30_LENDING) {
			R30_LENDING = r30_LENDING;
		}

		public String getR30_NOMINAL_INTEREST_RATE() {
			return R30_NOMINAL_INTEREST_RATE;
		}

		public void setR30_NOMINAL_INTEREST_RATE(String r30_NOMINAL_INTEREST_RATE) {
			R30_NOMINAL_INTEREST_RATE = r30_NOMINAL_INTEREST_RATE;
		}

		public String getR30_AVG_EFFECTIVE_RATE() {
			return R30_AVG_EFFECTIVE_RATE;
		}

		public void setR30_AVG_EFFECTIVE_RATE(String r30_AVG_EFFECTIVE_RATE) {
			R30_AVG_EFFECTIVE_RATE = r30_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR30_VOLUME() {
			return R30_VOLUME;
		}

		public void setR30_VOLUME(BigDecimal r30_VOLUME) {
			R30_VOLUME = r30_VOLUME;
		}

		public String getR31_LENDING() {
			return R31_LENDING;
		}

		public void setR31_LENDING(String r31_LENDING) {
			R31_LENDING = r31_LENDING;
		}

		public String getR31_NOMINAL_INTEREST_RATE() {
			return R31_NOMINAL_INTEREST_RATE;
		}

		public void setR31_NOMINAL_INTEREST_RATE(String r31_NOMINAL_INTEREST_RATE) {
			R31_NOMINAL_INTEREST_RATE = r31_NOMINAL_INTEREST_RATE;
		}

		public String getR31_AVG_EFFECTIVE_RATE() {
			return R31_AVG_EFFECTIVE_RATE;
		}

		public void setR31_AVG_EFFECTIVE_RATE(String r31_AVG_EFFECTIVE_RATE) {
			R31_AVG_EFFECTIVE_RATE = r31_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR31_VOLUME() {
			return R31_VOLUME;
		}

		public void setR31_VOLUME(BigDecimal r31_VOLUME) {
			R31_VOLUME = r31_VOLUME;
		}

		public String getR32_LENDING() {
			return R32_LENDING;
		}

		public void setR32_LENDING(String r32_LENDING) {
			R32_LENDING = r32_LENDING;
		}

		public String getR32_NOMINAL_INTEREST_RATE() {
			return R32_NOMINAL_INTEREST_RATE;
		}

		public void setR32_NOMINAL_INTEREST_RATE(String r32_NOMINAL_INTEREST_RATE) {
			R32_NOMINAL_INTEREST_RATE = r32_NOMINAL_INTEREST_RATE;
		}

		public String getR32_AVG_EFFECTIVE_RATE() {
			return R32_AVG_EFFECTIVE_RATE;
		}

		public void setR32_AVG_EFFECTIVE_RATE(String r32_AVG_EFFECTIVE_RATE) {
			R32_AVG_EFFECTIVE_RATE = r32_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR32_VOLUME() {
			return R32_VOLUME;
		}

		public void setR32_VOLUME(BigDecimal r32_VOLUME) {
			R32_VOLUME = r32_VOLUME;
		}

		public String getR33_LENDING() {
			return R33_LENDING;
		}

		public void setR33_LENDING(String r33_LENDING) {
			R33_LENDING = r33_LENDING;
		}

		public String getR33_NOMINAL_INTEREST_RATE() {
			return R33_NOMINAL_INTEREST_RATE;
		}

		public void setR33_NOMINAL_INTEREST_RATE(String r33_NOMINAL_INTEREST_RATE) {
			R33_NOMINAL_INTEREST_RATE = r33_NOMINAL_INTEREST_RATE;
		}

		public String getR33_AVG_EFFECTIVE_RATE() {
			return R33_AVG_EFFECTIVE_RATE;
		}

		public void setR33_AVG_EFFECTIVE_RATE(String r33_AVG_EFFECTIVE_RATE) {
			R33_AVG_EFFECTIVE_RATE = r33_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR33_VOLUME() {
			return R33_VOLUME;
		}

		public void setR33_VOLUME(BigDecimal r33_VOLUME) {
			R33_VOLUME = r33_VOLUME;
		}

		public String getR34_LENDING() {
			return R34_LENDING;
		}

		public void setR34_LENDING(String r34_LENDING) {
			R34_LENDING = r34_LENDING;
		}

		public String getR34_NOMINAL_INTEREST_RATE() {
			return R34_NOMINAL_INTEREST_RATE;
		}

		public void setR34_NOMINAL_INTEREST_RATE(String r34_NOMINAL_INTEREST_RATE) {
			R34_NOMINAL_INTEREST_RATE = r34_NOMINAL_INTEREST_RATE;
		}

		public String getR34_AVG_EFFECTIVE_RATE() {
			return R34_AVG_EFFECTIVE_RATE;
		}

		public void setR34_AVG_EFFECTIVE_RATE(String r34_AVG_EFFECTIVE_RATE) {
			R34_AVG_EFFECTIVE_RATE = r34_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR34_VOLUME() {
			return R34_VOLUME;
		}

		public void setR34_VOLUME(BigDecimal r34_VOLUME) {
			R34_VOLUME = r34_VOLUME;
		}

		public String getR35_LENDING() {
			return R35_LENDING;
		}

		public void setR35_LENDING(String r35_LENDING) {
			R35_LENDING = r35_LENDING;
		}

		public String getR35_NOMINAL_INTEREST_RATE() {
			return R35_NOMINAL_INTEREST_RATE;
		}

		public void setR35_NOMINAL_INTEREST_RATE(String r35_NOMINAL_INTEREST_RATE) {
			R35_NOMINAL_INTEREST_RATE = r35_NOMINAL_INTEREST_RATE;
		}

		public String getR35_AVG_EFFECTIVE_RATE() {
			return R35_AVG_EFFECTIVE_RATE;
		}

		public void setR35_AVG_EFFECTIVE_RATE(String r35_AVG_EFFECTIVE_RATE) {
			R35_AVG_EFFECTIVE_RATE = r35_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR35_VOLUME() {
			return R35_VOLUME;
		}

		public void setR35_VOLUME(BigDecimal r35_VOLUME) {
			R35_VOLUME = r35_VOLUME;
		}

		public String getR36_LENDING() {
			return R36_LENDING;
		}

		public void setR36_LENDING(String r36_LENDING) {
			R36_LENDING = r36_LENDING;
		}

		public String getR36_NOMINAL_INTEREST_RATE() {
			return R36_NOMINAL_INTEREST_RATE;
		}

		public void setR36_NOMINAL_INTEREST_RATE(String r36_NOMINAL_INTEREST_RATE) {
			R36_NOMINAL_INTEREST_RATE = r36_NOMINAL_INTEREST_RATE;
		}

		public String getR36_AVG_EFFECTIVE_RATE() {
			return R36_AVG_EFFECTIVE_RATE;
		}

		public void setR36_AVG_EFFECTIVE_RATE(String r36_AVG_EFFECTIVE_RATE) {
			R36_AVG_EFFECTIVE_RATE = r36_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR36_VOLUME() {
			return R36_VOLUME;
		}

		public void setR36_VOLUME(BigDecimal r36_VOLUME) {
			R36_VOLUME = r36_VOLUME;
		}

		public String getR37_LENDING() {
			return R37_LENDING;
		}

		public void setR37_LENDING(String r37_LENDING) {
			R37_LENDING = r37_LENDING;
		}

		public String getR37_NOMINAL_INTEREST_RATE() {
			return R37_NOMINAL_INTEREST_RATE;
		}

		public void setR37_NOMINAL_INTEREST_RATE(String r37_NOMINAL_INTEREST_RATE) {
			R37_NOMINAL_INTEREST_RATE = r37_NOMINAL_INTEREST_RATE;
		}

		public String getR37_AVG_EFFECTIVE_RATE() {
			return R37_AVG_EFFECTIVE_RATE;
		}

		public void setR37_AVG_EFFECTIVE_RATE(String r37_AVG_EFFECTIVE_RATE) {
			R37_AVG_EFFECTIVE_RATE = r37_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR37_VOLUME() {
			return R37_VOLUME;
		}

		public void setR37_VOLUME(BigDecimal r37_VOLUME) {
			R37_VOLUME = r37_VOLUME;
		}

		public String getR38_LENDING() {
			return R38_LENDING;
		}

		public void setR38_LENDING(String r38_LENDING) {
			R38_LENDING = r38_LENDING;
		}

		public String getR38_NOMINAL_INTEREST_RATE() {
			return R38_NOMINAL_INTEREST_RATE;
		}

		public void setR38_NOMINAL_INTEREST_RATE(String r38_NOMINAL_INTEREST_RATE) {
			R38_NOMINAL_INTEREST_RATE = r38_NOMINAL_INTEREST_RATE;
		}

		public String getR38_AVG_EFFECTIVE_RATE() {
			return R38_AVG_EFFECTIVE_RATE;
		}

		public void setR38_AVG_EFFECTIVE_RATE(String r38_AVG_EFFECTIVE_RATE) {
			R38_AVG_EFFECTIVE_RATE = r38_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR38_VOLUME() {
			return R38_VOLUME;
		}

		public void setR38_VOLUME(BigDecimal r38_VOLUME) {
			R38_VOLUME = r38_VOLUME;
		}

		public String getR39_LENDING() {
			return R39_LENDING;
		}

		public void setR39_LENDING(String r39_LENDING) {
			R39_LENDING = r39_LENDING;
		}

		public String getR39_NOMINAL_INTEREST_RATE() {
			return R39_NOMINAL_INTEREST_RATE;
		}

		public void setR39_NOMINAL_INTEREST_RATE(String r39_NOMINAL_INTEREST_RATE) {
			R39_NOMINAL_INTEREST_RATE = r39_NOMINAL_INTEREST_RATE;
		}

		public String getR39_AVG_EFFECTIVE_RATE() {
			return R39_AVG_EFFECTIVE_RATE;
		}

		public void setR39_AVG_EFFECTIVE_RATE(String r39_AVG_EFFECTIVE_RATE) {
			R39_AVG_EFFECTIVE_RATE = r39_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR39_VOLUME() {
			return R39_VOLUME;
		}

		public void setR39_VOLUME(BigDecimal r39_VOLUME) {
			R39_VOLUME = r39_VOLUME;
		}

		public String getR40_LENDING() {
			return R40_LENDING;
		}

		public void setR40_LENDING(String r40_LENDING) {
			R40_LENDING = r40_LENDING;
		}

		public String getR40_NOMINAL_INTEREST_RATE() {
			return R40_NOMINAL_INTEREST_RATE;
		}

		public void setR40_NOMINAL_INTEREST_RATE(String r40_NOMINAL_INTEREST_RATE) {
			R40_NOMINAL_INTEREST_RATE = r40_NOMINAL_INTEREST_RATE;
		}

		public String getR40_AVG_EFFECTIVE_RATE() {
			return R40_AVG_EFFECTIVE_RATE;
		}

		public void setR40_AVG_EFFECTIVE_RATE(String r40_AVG_EFFECTIVE_RATE) {
			R40_AVG_EFFECTIVE_RATE = r40_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR40_VOLUME() {
			return R40_VOLUME;
		}

		public void setR40_VOLUME(BigDecimal r40_VOLUME) {
			R40_VOLUME = r40_VOLUME;
		}

		public String getR41_LENDING() {
			return R41_LENDING;
		}

		public void setR41_LENDING(String r41_LENDING) {
			R41_LENDING = r41_LENDING;
		}

		public String getR41_NOMINAL_INTEREST_RATE() {
			return R41_NOMINAL_INTEREST_RATE;
		}

		public void setR41_NOMINAL_INTEREST_RATE(String r41_NOMINAL_INTEREST_RATE) {
			R41_NOMINAL_INTEREST_RATE = r41_NOMINAL_INTEREST_RATE;
		}

		public String getR41_AVG_EFFECTIVE_RATE() {
			return R41_AVG_EFFECTIVE_RATE;
		}

		public void setR41_AVG_EFFECTIVE_RATE(String r41_AVG_EFFECTIVE_RATE) {
			R41_AVG_EFFECTIVE_RATE = r41_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR41_VOLUME() {
			return R41_VOLUME;
		}

		public void setR41_VOLUME(BigDecimal r41_VOLUME) {
			R41_VOLUME = r41_VOLUME;
		}

		public String getR42_LENDING() {
			return R42_LENDING;
		}

		public void setR42_LENDING(String r42_LENDING) {
			R42_LENDING = r42_LENDING;
		}

		public String getR42_NOMINAL_INTEREST_RATE() {
			return R42_NOMINAL_INTEREST_RATE;
		}

		public void setR42_NOMINAL_INTEREST_RATE(String r42_NOMINAL_INTEREST_RATE) {
			R42_NOMINAL_INTEREST_RATE = r42_NOMINAL_INTEREST_RATE;
		}

		public String getR42_AVG_EFFECTIVE_RATE() {
			return R42_AVG_EFFECTIVE_RATE;
		}

		public void setR42_AVG_EFFECTIVE_RATE(String r42_AVG_EFFECTIVE_RATE) {
			R42_AVG_EFFECTIVE_RATE = r42_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR42_VOLUME() {
			return R42_VOLUME;
		}

		public void setR42_VOLUME(BigDecimal r42_VOLUME) {
			R42_VOLUME = r42_VOLUME;
		}

		public Date getReport_date() {
			return report_date;
		}

		public void setReport_date(Date report_date) {
			this.report_date = report_date;
		}

		public BigDecimal getReport_version() {
			return report_version;
		}

		public void setReport_version(BigDecimal report_version) {
			this.report_version = report_version;
		}

		public String getReport_frequency() {
			return report_frequency;
		}

		public void setReport_frequency(String report_frequency) {
			this.report_frequency = report_frequency;
		}

		public String getReport_code() {
			return report_code;
		}

		public void setReport_code(String report_code) {
			this.report_code = report_code;
		}

		public String getReport_desc() {
			return report_desc;
		}

		public void setReport_desc(String report_desc) {
			this.report_desc = report_desc;
		}

		public String getEntity_flg() {
			return entity_flg;
		}

		public void setEntity_flg(String entity_flg) {
			this.entity_flg = entity_flg;
		}

		public String getModify_flg() {
			return modify_flg;
		}

		public void setModify_flg(String modify_flg) {
			this.modify_flg = modify_flg;
		}

		public String getDel_flg() {
			return del_flg;
		}

		public void setDel_flg(String del_flg) {
			this.del_flg = del_flg;
		}
	}

	// =========================================================
	// Inner entity: M_INT_RATES_Archival_Summary_Entity
	// =========================================================
	public static class M_INT_RATES_Archival_Summary_Entity {
		private String R11_LENDING;
		private String R11_NOMINAL_INTEREST_RATE;
		private String R11_AVG_EFFECTIVE_RATE;
		private BigDecimal R11_VOLUME;
		private String R12_LENDING;
		private String R12_NOMINAL_INTEREST_RATE;
		private String R12_AVG_EFFECTIVE_RATE;
		private BigDecimal R12_VOLUME;
		private String R13_LENDING;
		private String R13_NOMINAL_INTEREST_RATE;
		private String R13_AVG_EFFECTIVE_RATE;
		private BigDecimal R13_VOLUME;
		private String R14_LENDING;
		private String R14_NOMINAL_INTEREST_RATE;
		private String R14_AVG_EFFECTIVE_RATE;
		private BigDecimal R14_VOLUME;
		private String R15_LENDING;
		private String R15_NOMINAL_INTEREST_RATE;
		private String R15_AVG_EFFECTIVE_RATE;
		private BigDecimal R15_VOLUME;
		private String R16_LENDING;
		private String R16_NOMINAL_INTEREST_RATE;
		private String R16_AVG_EFFECTIVE_RATE;
		private BigDecimal R16_VOLUME;
		private String R17_LENDING;
		private String R17_NOMINAL_INTEREST_RATE;
		private String R17_AVG_EFFECTIVE_RATE;
		private BigDecimal R17_VOLUME;
		private String R18_LENDING;
		private String R18_NOMINAL_INTEREST_RATE;
		private String R18_AVG_EFFECTIVE_RATE;
		private BigDecimal R18_VOLUME;
		private String R19_LENDING;
		private String R19_NOMINAL_INTEREST_RATE;
		private String R19_AVG_EFFECTIVE_RATE;
		private BigDecimal R19_VOLUME;
		private String R20_LENDING;
		private String R20_NOMINAL_INTEREST_RATE;
		private String R20_AVG_EFFECTIVE_RATE;
		private BigDecimal R20_VOLUME;
		private String R21_LENDING;
		private String R21_NOMINAL_INTEREST_RATE;
		private String R21_AVG_EFFECTIVE_RATE;
		private BigDecimal R21_VOLUME;
		private String R22_LENDING;
		private String R22_NOMINAL_INTEREST_RATE;
		private String R22_AVG_EFFECTIVE_RATE;
		private BigDecimal R22_VOLUME;
		private String R23_LENDING;
		private String R23_NOMINAL_INTEREST_RATE;
		private String R23_AVG_EFFECTIVE_RATE;
		private BigDecimal R23_VOLUME;
		private String R24_LENDING;
		private String R24_NOMINAL_INTEREST_RATE;
		private String R24_AVG_EFFECTIVE_RATE;
		private BigDecimal R24_VOLUME;
		private String R25_LENDING;
		private String R25_NOMINAL_INTEREST_RATE;
		private String R25_AVG_EFFECTIVE_RATE;
		private BigDecimal R25_VOLUME;
		private String R26_LENDING;
		private String R26_NOMINAL_INTEREST_RATE;
		private String R26_AVG_EFFECTIVE_RATE;
		private BigDecimal R26_VOLUME;
		private String R27_LENDING;
		private String R27_NOMINAL_INTEREST_RATE;
		private String R27_AVG_EFFECTIVE_RATE;
		private BigDecimal R27_VOLUME;
		private String R28_LENDING;
		private String R28_NOMINAL_INTEREST_RATE;
		private String R28_AVG_EFFECTIVE_RATE;
		private BigDecimal R28_VOLUME;
		private String R29_LENDING;
		private String R29_NOMINAL_INTEREST_RATE;
		private String R29_AVG_EFFECTIVE_RATE;
		private BigDecimal R29_VOLUME;
		private String R30_LENDING;
		private String R30_NOMINAL_INTEREST_RATE;
		private String R30_AVG_EFFECTIVE_RATE;
		private BigDecimal R30_VOLUME;
		private String R31_LENDING;
		private String R31_NOMINAL_INTEREST_RATE;
		private String R31_AVG_EFFECTIVE_RATE;
		private BigDecimal R31_VOLUME;
		private String R32_LENDING;
		private String R32_NOMINAL_INTEREST_RATE;
		private String R32_AVG_EFFECTIVE_RATE;
		private BigDecimal R32_VOLUME;
		private String R33_LENDING;
		private String R33_NOMINAL_INTEREST_RATE;
		private String R33_AVG_EFFECTIVE_RATE;
		private BigDecimal R33_VOLUME;
		private String R34_LENDING;
		private String R34_NOMINAL_INTEREST_RATE;
		private String R34_AVG_EFFECTIVE_RATE;
		private BigDecimal R34_VOLUME;
		private String R35_LENDING;
		private String R35_NOMINAL_INTEREST_RATE;
		private String R35_AVG_EFFECTIVE_RATE;
		private BigDecimal R35_VOLUME;
		private String R36_LENDING;
		private String R36_NOMINAL_INTEREST_RATE;
		private String R36_AVG_EFFECTIVE_RATE;
		private BigDecimal R36_VOLUME;
		private String R37_LENDING;
		private String R37_NOMINAL_INTEREST_RATE;
		private String R37_AVG_EFFECTIVE_RATE;
		private BigDecimal R37_VOLUME;
		private String R38_LENDING;
		private String R38_NOMINAL_INTEREST_RATE;
		private String R38_AVG_EFFECTIVE_RATE;
		private BigDecimal R38_VOLUME;
		private String R39_LENDING;
		private String R39_NOMINAL_INTEREST_RATE;
		private String R39_AVG_EFFECTIVE_RATE;
		private BigDecimal R39_VOLUME;
		private String R40_LENDING;
		private String R40_NOMINAL_INTEREST_RATE;
		private String R40_AVG_EFFECTIVE_RATE;
		private BigDecimal R40_VOLUME;
		private String R41_LENDING;
		private String R41_NOMINAL_INTEREST_RATE;
		private String R41_AVG_EFFECTIVE_RATE;
		private BigDecimal R41_VOLUME;
		private String R42_LENDING;
		private String R42_NOMINAL_INTEREST_RATE;
		private String R42_AVG_EFFECTIVE_RATE;
		private BigDecimal R42_VOLUME;

		private Date report_date;
		private BigDecimal report_version;
		private Date reportResubDate;
		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		public String getR11_LENDING() {
			return R11_LENDING;
		}

		public void setR11_LENDING(String r11_LENDING) {
			R11_LENDING = r11_LENDING;
		}

		public String getR11_NOMINAL_INTEREST_RATE() {
			return R11_NOMINAL_INTEREST_RATE;
		}

		public void setR11_NOMINAL_INTEREST_RATE(String r11_NOMINAL_INTEREST_RATE) {
			R11_NOMINAL_INTEREST_RATE = r11_NOMINAL_INTEREST_RATE;
		}

		public String getR11_AVG_EFFECTIVE_RATE() {
			return R11_AVG_EFFECTIVE_RATE;
		}

		public void setR11_AVG_EFFECTIVE_RATE(String r11_AVG_EFFECTIVE_RATE) {
			R11_AVG_EFFECTIVE_RATE = r11_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR11_VOLUME() {
			return R11_VOLUME;
		}

		public void setR11_VOLUME(BigDecimal r11_VOLUME) {
			R11_VOLUME = r11_VOLUME;
		}

		public String getR12_LENDING() {
			return R12_LENDING;
		}

		public void setR12_LENDING(String r12_LENDING) {
			R12_LENDING = r12_LENDING;
		}

		public String getR12_NOMINAL_INTEREST_RATE() {
			return R12_NOMINAL_INTEREST_RATE;
		}

		public void setR12_NOMINAL_INTEREST_RATE(String r12_NOMINAL_INTEREST_RATE) {
			R12_NOMINAL_INTEREST_RATE = r12_NOMINAL_INTEREST_RATE;
		}

		public String getR12_AVG_EFFECTIVE_RATE() {
			return R12_AVG_EFFECTIVE_RATE;
		}

		public void setR12_AVG_EFFECTIVE_RATE(String r12_AVG_EFFECTIVE_RATE) {
			R12_AVG_EFFECTIVE_RATE = r12_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR12_VOLUME() {
			return R12_VOLUME;
		}

		public void setR12_VOLUME(BigDecimal r12_VOLUME) {
			R12_VOLUME = r12_VOLUME;
		}

		public String getR13_LENDING() {
			return R13_LENDING;
		}

		public void setR13_LENDING(String r13_LENDING) {
			R13_LENDING = r13_LENDING;
		}

		public String getR13_NOMINAL_INTEREST_RATE() {
			return R13_NOMINAL_INTEREST_RATE;
		}

		public void setR13_NOMINAL_INTEREST_RATE(String r13_NOMINAL_INTEREST_RATE) {
			R13_NOMINAL_INTEREST_RATE = r13_NOMINAL_INTEREST_RATE;
		}

		public String getR13_AVG_EFFECTIVE_RATE() {
			return R13_AVG_EFFECTIVE_RATE;
		}

		public void setR13_AVG_EFFECTIVE_RATE(String r13_AVG_EFFECTIVE_RATE) {
			R13_AVG_EFFECTIVE_RATE = r13_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR13_VOLUME() {
			return R13_VOLUME;
		}

		public void setR13_VOLUME(BigDecimal r13_VOLUME) {
			R13_VOLUME = r13_VOLUME;
		}

		public String getR14_LENDING() {
			return R14_LENDING;
		}

		public void setR14_LENDING(String r14_LENDING) {
			R14_LENDING = r14_LENDING;
		}

		public String getR14_NOMINAL_INTEREST_RATE() {
			return R14_NOMINAL_INTEREST_RATE;
		}

		public void setR14_NOMINAL_INTEREST_RATE(String r14_NOMINAL_INTEREST_RATE) {
			R14_NOMINAL_INTEREST_RATE = r14_NOMINAL_INTEREST_RATE;
		}

		public String getR14_AVG_EFFECTIVE_RATE() {
			return R14_AVG_EFFECTIVE_RATE;
		}

		public void setR14_AVG_EFFECTIVE_RATE(String r14_AVG_EFFECTIVE_RATE) {
			R14_AVG_EFFECTIVE_RATE = r14_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR14_VOLUME() {
			return R14_VOLUME;
		}

		public void setR14_VOLUME(BigDecimal r14_VOLUME) {
			R14_VOLUME = r14_VOLUME;
		}

		public String getR15_LENDING() {
			return R15_LENDING;
		}

		public void setR15_LENDING(String r15_LENDING) {
			R15_LENDING = r15_LENDING;
		}

		public String getR15_NOMINAL_INTEREST_RATE() {
			return R15_NOMINAL_INTEREST_RATE;
		}

		public void setR15_NOMINAL_INTEREST_RATE(String r15_NOMINAL_INTEREST_RATE) {
			R15_NOMINAL_INTEREST_RATE = r15_NOMINAL_INTEREST_RATE;
		}

		public String getR15_AVG_EFFECTIVE_RATE() {
			return R15_AVG_EFFECTIVE_RATE;
		}

		public void setR15_AVG_EFFECTIVE_RATE(String r15_AVG_EFFECTIVE_RATE) {
			R15_AVG_EFFECTIVE_RATE = r15_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR15_VOLUME() {
			return R15_VOLUME;
		}

		public void setR15_VOLUME(BigDecimal r15_VOLUME) {
			R15_VOLUME = r15_VOLUME;
		}

		public String getR16_LENDING() {
			return R16_LENDING;
		}

		public void setR16_LENDING(String r16_LENDING) {
			R16_LENDING = r16_LENDING;
		}

		public String getR16_NOMINAL_INTEREST_RATE() {
			return R16_NOMINAL_INTEREST_RATE;
		}

		public void setR16_NOMINAL_INTEREST_RATE(String r16_NOMINAL_INTEREST_RATE) {
			R16_NOMINAL_INTEREST_RATE = r16_NOMINAL_INTEREST_RATE;
		}

		public String getR16_AVG_EFFECTIVE_RATE() {
			return R16_AVG_EFFECTIVE_RATE;
		}

		public void setR16_AVG_EFFECTIVE_RATE(String r16_AVG_EFFECTIVE_RATE) {
			R16_AVG_EFFECTIVE_RATE = r16_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR16_VOLUME() {
			return R16_VOLUME;
		}

		public void setR16_VOLUME(BigDecimal r16_VOLUME) {
			R16_VOLUME = r16_VOLUME;
		}

		public String getR17_LENDING() {
			return R17_LENDING;
		}

		public void setR17_LENDING(String r17_LENDING) {
			R17_LENDING = r17_LENDING;
		}

		public String getR17_NOMINAL_INTEREST_RATE() {
			return R17_NOMINAL_INTEREST_RATE;
		}

		public void setR17_NOMINAL_INTEREST_RATE(String r17_NOMINAL_INTEREST_RATE) {
			R17_NOMINAL_INTEREST_RATE = r17_NOMINAL_INTEREST_RATE;
		}

		public String getR17_AVG_EFFECTIVE_RATE() {
			return R17_AVG_EFFECTIVE_RATE;
		}

		public void setR17_AVG_EFFECTIVE_RATE(String r17_AVG_EFFECTIVE_RATE) {
			R17_AVG_EFFECTIVE_RATE = r17_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR17_VOLUME() {
			return R17_VOLUME;
		}

		public void setR17_VOLUME(BigDecimal r17_VOLUME) {
			R17_VOLUME = r17_VOLUME;
		}

		public String getR18_LENDING() {
			return R18_LENDING;
		}

		public void setR18_LENDING(String r18_LENDING) {
			R18_LENDING = r18_LENDING;
		}

		public String getR18_NOMINAL_INTEREST_RATE() {
			return R18_NOMINAL_INTEREST_RATE;
		}

		public void setR18_NOMINAL_INTEREST_RATE(String r18_NOMINAL_INTEREST_RATE) {
			R18_NOMINAL_INTEREST_RATE = r18_NOMINAL_INTEREST_RATE;
		}

		public String getR18_AVG_EFFECTIVE_RATE() {
			return R18_AVG_EFFECTIVE_RATE;
		}

		public void setR18_AVG_EFFECTIVE_RATE(String r18_AVG_EFFECTIVE_RATE) {
			R18_AVG_EFFECTIVE_RATE = r18_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR18_VOLUME() {
			return R18_VOLUME;
		}

		public void setR18_VOLUME(BigDecimal r18_VOLUME) {
			R18_VOLUME = r18_VOLUME;
		}

		public String getR19_LENDING() {
			return R19_LENDING;
		}

		public void setR19_LENDING(String r19_LENDING) {
			R19_LENDING = r19_LENDING;
		}

		public String getR19_NOMINAL_INTEREST_RATE() {
			return R19_NOMINAL_INTEREST_RATE;
		}

		public void setR19_NOMINAL_INTEREST_RATE(String r19_NOMINAL_INTEREST_RATE) {
			R19_NOMINAL_INTEREST_RATE = r19_NOMINAL_INTEREST_RATE;
		}

		public String getR19_AVG_EFFECTIVE_RATE() {
			return R19_AVG_EFFECTIVE_RATE;
		}

		public void setR19_AVG_EFFECTIVE_RATE(String r19_AVG_EFFECTIVE_RATE) {
			R19_AVG_EFFECTIVE_RATE = r19_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR19_VOLUME() {
			return R19_VOLUME;
		}

		public void setR19_VOLUME(BigDecimal r19_VOLUME) {
			R19_VOLUME = r19_VOLUME;
		}

		public String getR20_LENDING() {
			return R20_LENDING;
		}

		public void setR20_LENDING(String r20_LENDING) {
			R20_LENDING = r20_LENDING;
		}

		public String getR20_NOMINAL_INTEREST_RATE() {
			return R20_NOMINAL_INTEREST_RATE;
		}

		public void setR20_NOMINAL_INTEREST_RATE(String r20_NOMINAL_INTEREST_RATE) {
			R20_NOMINAL_INTEREST_RATE = r20_NOMINAL_INTEREST_RATE;
		}

		public String getR20_AVG_EFFECTIVE_RATE() {
			return R20_AVG_EFFECTIVE_RATE;
		}

		public void setR20_AVG_EFFECTIVE_RATE(String r20_AVG_EFFECTIVE_RATE) {
			R20_AVG_EFFECTIVE_RATE = r20_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR20_VOLUME() {
			return R20_VOLUME;
		}

		public void setR20_VOLUME(BigDecimal r20_VOLUME) {
			R20_VOLUME = r20_VOLUME;
		}

		public String getR21_LENDING() {
			return R21_LENDING;
		}

		public void setR21_LENDING(String r21_LENDING) {
			R21_LENDING = r21_LENDING;
		}

		public String getR21_NOMINAL_INTEREST_RATE() {
			return R21_NOMINAL_INTEREST_RATE;
		}

		public void setR21_NOMINAL_INTEREST_RATE(String r21_NOMINAL_INTEREST_RATE) {
			R21_NOMINAL_INTEREST_RATE = r21_NOMINAL_INTEREST_RATE;
		}

		public String getR21_AVG_EFFECTIVE_RATE() {
			return R21_AVG_EFFECTIVE_RATE;
		}

		public void setR21_AVG_EFFECTIVE_RATE(String r21_AVG_EFFECTIVE_RATE) {
			R21_AVG_EFFECTIVE_RATE = r21_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR21_VOLUME() {
			return R21_VOLUME;
		}

		public void setR21_VOLUME(BigDecimal r21_VOLUME) {
			R21_VOLUME = r21_VOLUME;
		}

		public String getR22_LENDING() {
			return R22_LENDING;
		}

		public void setR22_LENDING(String r22_LENDING) {
			R22_LENDING = r22_LENDING;
		}

		public String getR22_NOMINAL_INTEREST_RATE() {
			return R22_NOMINAL_INTEREST_RATE;
		}

		public void setR22_NOMINAL_INTEREST_RATE(String r22_NOMINAL_INTEREST_RATE) {
			R22_NOMINAL_INTEREST_RATE = r22_NOMINAL_INTEREST_RATE;
		}

		public String getR22_AVG_EFFECTIVE_RATE() {
			return R22_AVG_EFFECTIVE_RATE;
		}

		public void setR22_AVG_EFFECTIVE_RATE(String r22_AVG_EFFECTIVE_RATE) {
			R22_AVG_EFFECTIVE_RATE = r22_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR22_VOLUME() {
			return R22_VOLUME;
		}

		public void setR22_VOLUME(BigDecimal r22_VOLUME) {
			R22_VOLUME = r22_VOLUME;
		}

		public String getR23_LENDING() {
			return R23_LENDING;
		}

		public void setR23_LENDING(String r23_LENDING) {
			R23_LENDING = r23_LENDING;
		}

		public String getR23_NOMINAL_INTEREST_RATE() {
			return R23_NOMINAL_INTEREST_RATE;
		}

		public void setR23_NOMINAL_INTEREST_RATE(String r23_NOMINAL_INTEREST_RATE) {
			R23_NOMINAL_INTEREST_RATE = r23_NOMINAL_INTEREST_RATE;
		}

		public String getR23_AVG_EFFECTIVE_RATE() {
			return R23_AVG_EFFECTIVE_RATE;
		}

		public void setR23_AVG_EFFECTIVE_RATE(String r23_AVG_EFFECTIVE_RATE) {
			R23_AVG_EFFECTIVE_RATE = r23_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR23_VOLUME() {
			return R23_VOLUME;
		}

		public void setR23_VOLUME(BigDecimal r23_VOLUME) {
			R23_VOLUME = r23_VOLUME;
		}

		public String getR24_LENDING() {
			return R24_LENDING;
		}

		public void setR24_LENDING(String r24_LENDING) {
			R24_LENDING = r24_LENDING;
		}

		public String getR24_NOMINAL_INTEREST_RATE() {
			return R24_NOMINAL_INTEREST_RATE;
		}

		public void setR24_NOMINAL_INTEREST_RATE(String r24_NOMINAL_INTEREST_RATE) {
			R24_NOMINAL_INTEREST_RATE = r24_NOMINAL_INTEREST_RATE;
		}

		public String getR24_AVG_EFFECTIVE_RATE() {
			return R24_AVG_EFFECTIVE_RATE;
		}

		public void setR24_AVG_EFFECTIVE_RATE(String r24_AVG_EFFECTIVE_RATE) {
			R24_AVG_EFFECTIVE_RATE = r24_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR24_VOLUME() {
			return R24_VOLUME;
		}

		public void setR24_VOLUME(BigDecimal r24_VOLUME) {
			R24_VOLUME = r24_VOLUME;
		}

		public String getR25_LENDING() {
			return R25_LENDING;
		}

		public void setR25_LENDING(String r25_LENDING) {
			R25_LENDING = r25_LENDING;
		}

		public String getR25_NOMINAL_INTEREST_RATE() {
			return R25_NOMINAL_INTEREST_RATE;
		}

		public void setR25_NOMINAL_INTEREST_RATE(String r25_NOMINAL_INTEREST_RATE) {
			R25_NOMINAL_INTEREST_RATE = r25_NOMINAL_INTEREST_RATE;
		}

		public String getR25_AVG_EFFECTIVE_RATE() {
			return R25_AVG_EFFECTIVE_RATE;
		}

		public void setR25_AVG_EFFECTIVE_RATE(String r25_AVG_EFFECTIVE_RATE) {
			R25_AVG_EFFECTIVE_RATE = r25_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR25_VOLUME() {
			return R25_VOLUME;
		}

		public void setR25_VOLUME(BigDecimal r25_VOLUME) {
			R25_VOLUME = r25_VOLUME;
		}

		public String getR26_LENDING() {
			return R26_LENDING;
		}

		public void setR26_LENDING(String r26_LENDING) {
			R26_LENDING = r26_LENDING;
		}

		public String getR26_NOMINAL_INTEREST_RATE() {
			return R26_NOMINAL_INTEREST_RATE;
		}

		public void setR26_NOMINAL_INTEREST_RATE(String r26_NOMINAL_INTEREST_RATE) {
			R26_NOMINAL_INTEREST_RATE = r26_NOMINAL_INTEREST_RATE;
		}

		public String getR26_AVG_EFFECTIVE_RATE() {
			return R26_AVG_EFFECTIVE_RATE;
		}

		public void setR26_AVG_EFFECTIVE_RATE(String r26_AVG_EFFECTIVE_RATE) {
			R26_AVG_EFFECTIVE_RATE = r26_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR26_VOLUME() {
			return R26_VOLUME;
		}

		public void setR26_VOLUME(BigDecimal r26_VOLUME) {
			R26_VOLUME = r26_VOLUME;
		}

		public String getR27_LENDING() {
			return R27_LENDING;
		}

		public void setR27_LENDING(String r27_LENDING) {
			R27_LENDING = r27_LENDING;
		}

		public String getR27_NOMINAL_INTEREST_RATE() {
			return R27_NOMINAL_INTEREST_RATE;
		}

		public void setR27_NOMINAL_INTEREST_RATE(String r27_NOMINAL_INTEREST_RATE) {
			R27_NOMINAL_INTEREST_RATE = r27_NOMINAL_INTEREST_RATE;
		}

		public String getR27_AVG_EFFECTIVE_RATE() {
			return R27_AVG_EFFECTIVE_RATE;
		}

		public void setR27_AVG_EFFECTIVE_RATE(String r27_AVG_EFFECTIVE_RATE) {
			R27_AVG_EFFECTIVE_RATE = r27_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR27_VOLUME() {
			return R27_VOLUME;
		}

		public void setR27_VOLUME(BigDecimal r27_VOLUME) {
			R27_VOLUME = r27_VOLUME;
		}

		public String getR28_LENDING() {
			return R28_LENDING;
		}

		public void setR28_LENDING(String r28_LENDING) {
			R28_LENDING = r28_LENDING;
		}

		public String getR28_NOMINAL_INTEREST_RATE() {
			return R28_NOMINAL_INTEREST_RATE;
		}

		public void setR28_NOMINAL_INTEREST_RATE(String r28_NOMINAL_INTEREST_RATE) {
			R28_NOMINAL_INTEREST_RATE = r28_NOMINAL_INTEREST_RATE;
		}

		public String getR28_AVG_EFFECTIVE_RATE() {
			return R28_AVG_EFFECTIVE_RATE;
		}

		public void setR28_AVG_EFFECTIVE_RATE(String r28_AVG_EFFECTIVE_RATE) {
			R28_AVG_EFFECTIVE_RATE = r28_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR28_VOLUME() {
			return R28_VOLUME;
		}

		public void setR28_VOLUME(BigDecimal r28_VOLUME) {
			R28_VOLUME = r28_VOLUME;
		}

		public String getR29_LENDING() {
			return R29_LENDING;
		}

		public void setR29_LENDING(String r29_LENDING) {
			R29_LENDING = r29_LENDING;
		}

		public String getR29_NOMINAL_INTEREST_RATE() {
			return R29_NOMINAL_INTEREST_RATE;
		}

		public void setR29_NOMINAL_INTEREST_RATE(String r29_NOMINAL_INTEREST_RATE) {
			R29_NOMINAL_INTEREST_RATE = r29_NOMINAL_INTEREST_RATE;
		}

		public String getR29_AVG_EFFECTIVE_RATE() {
			return R29_AVG_EFFECTIVE_RATE;
		}

		public void setR29_AVG_EFFECTIVE_RATE(String r29_AVG_EFFECTIVE_RATE) {
			R29_AVG_EFFECTIVE_RATE = r29_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR29_VOLUME() {
			return R29_VOLUME;
		}

		public void setR29_VOLUME(BigDecimal r29_VOLUME) {
			R29_VOLUME = r29_VOLUME;
		}

		public String getR30_LENDING() {
			return R30_LENDING;
		}

		public void setR30_LENDING(String r30_LENDING) {
			R30_LENDING = r30_LENDING;
		}

		public String getR30_NOMINAL_INTEREST_RATE() {
			return R30_NOMINAL_INTEREST_RATE;
		}

		public void setR30_NOMINAL_INTEREST_RATE(String r30_NOMINAL_INTEREST_RATE) {
			R30_NOMINAL_INTEREST_RATE = r30_NOMINAL_INTEREST_RATE;
		}

		public String getR30_AVG_EFFECTIVE_RATE() {
			return R30_AVG_EFFECTIVE_RATE;
		}

		public void setR30_AVG_EFFECTIVE_RATE(String r30_AVG_EFFECTIVE_RATE) {
			R30_AVG_EFFECTIVE_RATE = r30_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR30_VOLUME() {
			return R30_VOLUME;
		}

		public void setR30_VOLUME(BigDecimal r30_VOLUME) {
			R30_VOLUME = r30_VOLUME;
		}

		public String getR31_LENDING() {
			return R31_LENDING;
		}

		public void setR31_LENDING(String r31_LENDING) {
			R31_LENDING = r31_LENDING;
		}

		public String getR31_NOMINAL_INTEREST_RATE() {
			return R31_NOMINAL_INTEREST_RATE;
		}

		public void setR31_NOMINAL_INTEREST_RATE(String r31_NOMINAL_INTEREST_RATE) {
			R31_NOMINAL_INTEREST_RATE = r31_NOMINAL_INTEREST_RATE;
		}

		public String getR31_AVG_EFFECTIVE_RATE() {
			return R31_AVG_EFFECTIVE_RATE;
		}

		public void setR31_AVG_EFFECTIVE_RATE(String r31_AVG_EFFECTIVE_RATE) {
			R31_AVG_EFFECTIVE_RATE = r31_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR31_VOLUME() {
			return R31_VOLUME;
		}

		public void setR31_VOLUME(BigDecimal r31_VOLUME) {
			R31_VOLUME = r31_VOLUME;
		}

		public String getR32_LENDING() {
			return R32_LENDING;
		}

		public void setR32_LENDING(String r32_LENDING) {
			R32_LENDING = r32_LENDING;
		}

		public String getR32_NOMINAL_INTEREST_RATE() {
			return R32_NOMINAL_INTEREST_RATE;
		}

		public void setR32_NOMINAL_INTEREST_RATE(String r32_NOMINAL_INTEREST_RATE) {
			R32_NOMINAL_INTEREST_RATE = r32_NOMINAL_INTEREST_RATE;
		}

		public String getR32_AVG_EFFECTIVE_RATE() {
			return R32_AVG_EFFECTIVE_RATE;
		}

		public void setR32_AVG_EFFECTIVE_RATE(String r32_AVG_EFFECTIVE_RATE) {
			R32_AVG_EFFECTIVE_RATE = r32_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR32_VOLUME() {
			return R32_VOLUME;
		}

		public void setR32_VOLUME(BigDecimal r32_VOLUME) {
			R32_VOLUME = r32_VOLUME;
		}

		public String getR33_LENDING() {
			return R33_LENDING;
		}

		public void setR33_LENDING(String r33_LENDING) {
			R33_LENDING = r33_LENDING;
		}

		public String getR33_NOMINAL_INTEREST_RATE() {
			return R33_NOMINAL_INTEREST_RATE;
		}

		public void setR33_NOMINAL_INTEREST_RATE(String r33_NOMINAL_INTEREST_RATE) {
			R33_NOMINAL_INTEREST_RATE = r33_NOMINAL_INTEREST_RATE;
		}

		public String getR33_AVG_EFFECTIVE_RATE() {
			return R33_AVG_EFFECTIVE_RATE;
		}

		public void setR33_AVG_EFFECTIVE_RATE(String r33_AVG_EFFECTIVE_RATE) {
			R33_AVG_EFFECTIVE_RATE = r33_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR33_VOLUME() {
			return R33_VOLUME;
		}

		public void setR33_VOLUME(BigDecimal r33_VOLUME) {
			R33_VOLUME = r33_VOLUME;
		}

		public String getR34_LENDING() {
			return R34_LENDING;
		}

		public void setR34_LENDING(String r34_LENDING) {
			R34_LENDING = r34_LENDING;
		}

		public String getR34_NOMINAL_INTEREST_RATE() {
			return R34_NOMINAL_INTEREST_RATE;
		}

		public void setR34_NOMINAL_INTEREST_RATE(String r34_NOMINAL_INTEREST_RATE) {
			R34_NOMINAL_INTEREST_RATE = r34_NOMINAL_INTEREST_RATE;
		}

		public String getR34_AVG_EFFECTIVE_RATE() {
			return R34_AVG_EFFECTIVE_RATE;
		}

		public void setR34_AVG_EFFECTIVE_RATE(String r34_AVG_EFFECTIVE_RATE) {
			R34_AVG_EFFECTIVE_RATE = r34_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR34_VOLUME() {
			return R34_VOLUME;
		}

		public void setR34_VOLUME(BigDecimal r34_VOLUME) {
			R34_VOLUME = r34_VOLUME;
		}

		public String getR35_LENDING() {
			return R35_LENDING;
		}

		public void setR35_LENDING(String r35_LENDING) {
			R35_LENDING = r35_LENDING;
		}

		public String getR35_NOMINAL_INTEREST_RATE() {
			return R35_NOMINAL_INTEREST_RATE;
		}

		public void setR35_NOMINAL_INTEREST_RATE(String r35_NOMINAL_INTEREST_RATE) {
			R35_NOMINAL_INTEREST_RATE = r35_NOMINAL_INTEREST_RATE;
		}

		public String getR35_AVG_EFFECTIVE_RATE() {
			return R35_AVG_EFFECTIVE_RATE;
		}

		public void setR35_AVG_EFFECTIVE_RATE(String r35_AVG_EFFECTIVE_RATE) {
			R35_AVG_EFFECTIVE_RATE = r35_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR35_VOLUME() {
			return R35_VOLUME;
		}

		public void setR35_VOLUME(BigDecimal r35_VOLUME) {
			R35_VOLUME = r35_VOLUME;
		}

		public String getR36_LENDING() {
			return R36_LENDING;
		}

		public void setR36_LENDING(String r36_LENDING) {
			R36_LENDING = r36_LENDING;
		}

		public String getR36_NOMINAL_INTEREST_RATE() {
			return R36_NOMINAL_INTEREST_RATE;
		}

		public void setR36_NOMINAL_INTEREST_RATE(String r36_NOMINAL_INTEREST_RATE) {
			R36_NOMINAL_INTEREST_RATE = r36_NOMINAL_INTEREST_RATE;
		}

		public String getR36_AVG_EFFECTIVE_RATE() {
			return R36_AVG_EFFECTIVE_RATE;
		}

		public void setR36_AVG_EFFECTIVE_RATE(String r36_AVG_EFFECTIVE_RATE) {
			R36_AVG_EFFECTIVE_RATE = r36_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR36_VOLUME() {
			return R36_VOLUME;
		}

		public void setR36_VOLUME(BigDecimal r36_VOLUME) {
			R36_VOLUME = r36_VOLUME;
		}

		public String getR37_LENDING() {
			return R37_LENDING;
		}

		public void setR37_LENDING(String r37_LENDING) {
			R37_LENDING = r37_LENDING;
		}

		public String getR37_NOMINAL_INTEREST_RATE() {
			return R37_NOMINAL_INTEREST_RATE;
		}

		public void setR37_NOMINAL_INTEREST_RATE(String r37_NOMINAL_INTEREST_RATE) {
			R37_NOMINAL_INTEREST_RATE = r37_NOMINAL_INTEREST_RATE;
		}

		public String getR37_AVG_EFFECTIVE_RATE() {
			return R37_AVG_EFFECTIVE_RATE;
		}

		public void setR37_AVG_EFFECTIVE_RATE(String r37_AVG_EFFECTIVE_RATE) {
			R37_AVG_EFFECTIVE_RATE = r37_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR37_VOLUME() {
			return R37_VOLUME;
		}

		public void setR37_VOLUME(BigDecimal r37_VOLUME) {
			R37_VOLUME = r37_VOLUME;
		}

		public String getR38_LENDING() {
			return R38_LENDING;
		}

		public void setR38_LENDING(String r38_LENDING) {
			R38_LENDING = r38_LENDING;
		}

		public String getR38_NOMINAL_INTEREST_RATE() {
			return R38_NOMINAL_INTEREST_RATE;
		}

		public void setR38_NOMINAL_INTEREST_RATE(String r38_NOMINAL_INTEREST_RATE) {
			R38_NOMINAL_INTEREST_RATE = r38_NOMINAL_INTEREST_RATE;
		}

		public String getR38_AVG_EFFECTIVE_RATE() {
			return R38_AVG_EFFECTIVE_RATE;
		}

		public void setR38_AVG_EFFECTIVE_RATE(String r38_AVG_EFFECTIVE_RATE) {
			R38_AVG_EFFECTIVE_RATE = r38_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR38_VOLUME() {
			return R38_VOLUME;
		}

		public void setR38_VOLUME(BigDecimal r38_VOLUME) {
			R38_VOLUME = r38_VOLUME;
		}

		public String getR39_LENDING() {
			return R39_LENDING;
		}

		public void setR39_LENDING(String r39_LENDING) {
			R39_LENDING = r39_LENDING;
		}

		public String getR39_NOMINAL_INTEREST_RATE() {
			return R39_NOMINAL_INTEREST_RATE;
		}

		public void setR39_NOMINAL_INTEREST_RATE(String r39_NOMINAL_INTEREST_RATE) {
			R39_NOMINAL_INTEREST_RATE = r39_NOMINAL_INTEREST_RATE;
		}

		public String getR39_AVG_EFFECTIVE_RATE() {
			return R39_AVG_EFFECTIVE_RATE;
		}

		public void setR39_AVG_EFFECTIVE_RATE(String r39_AVG_EFFECTIVE_RATE) {
			R39_AVG_EFFECTIVE_RATE = r39_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR39_VOLUME() {
			return R39_VOLUME;
		}

		public void setR39_VOLUME(BigDecimal r39_VOLUME) {
			R39_VOLUME = r39_VOLUME;
		}

		public String getR40_LENDING() {
			return R40_LENDING;
		}

		public void setR40_LENDING(String r40_LENDING) {
			R40_LENDING = r40_LENDING;
		}

		public String getR40_NOMINAL_INTEREST_RATE() {
			return R40_NOMINAL_INTEREST_RATE;
		}

		public void setR40_NOMINAL_INTEREST_RATE(String r40_NOMINAL_INTEREST_RATE) {
			R40_NOMINAL_INTEREST_RATE = r40_NOMINAL_INTEREST_RATE;
		}

		public String getR40_AVG_EFFECTIVE_RATE() {
			return R40_AVG_EFFECTIVE_RATE;
		}

		public void setR40_AVG_EFFECTIVE_RATE(String r40_AVG_EFFECTIVE_RATE) {
			R40_AVG_EFFECTIVE_RATE = r40_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR40_VOLUME() {
			return R40_VOLUME;
		}

		public void setR40_VOLUME(BigDecimal r40_VOLUME) {
			R40_VOLUME = r40_VOLUME;
		}

		public String getR41_LENDING() {
			return R41_LENDING;
		}

		public void setR41_LENDING(String r41_LENDING) {
			R41_LENDING = r41_LENDING;
		}

		public String getR41_NOMINAL_INTEREST_RATE() {
			return R41_NOMINAL_INTEREST_RATE;
		}

		public void setR41_NOMINAL_INTEREST_RATE(String r41_NOMINAL_INTEREST_RATE) {
			R41_NOMINAL_INTEREST_RATE = r41_NOMINAL_INTEREST_RATE;
		}

		public String getR41_AVG_EFFECTIVE_RATE() {
			return R41_AVG_EFFECTIVE_RATE;
		}

		public void setR41_AVG_EFFECTIVE_RATE(String r41_AVG_EFFECTIVE_RATE) {
			R41_AVG_EFFECTIVE_RATE = r41_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR41_VOLUME() {
			return R41_VOLUME;
		}

		public void setR41_VOLUME(BigDecimal r41_VOLUME) {
			R41_VOLUME = r41_VOLUME;
		}

		public String getR42_LENDING() {
			return R42_LENDING;
		}

		public void setR42_LENDING(String r42_LENDING) {
			R42_LENDING = r42_LENDING;
		}

		public String getR42_NOMINAL_INTEREST_RATE() {
			return R42_NOMINAL_INTEREST_RATE;
		}

		public void setR42_NOMINAL_INTEREST_RATE(String r42_NOMINAL_INTEREST_RATE) {
			R42_NOMINAL_INTEREST_RATE = r42_NOMINAL_INTEREST_RATE;
		}

		public String getR42_AVG_EFFECTIVE_RATE() {
			return R42_AVG_EFFECTIVE_RATE;
		}

		public void setR42_AVG_EFFECTIVE_RATE(String r42_AVG_EFFECTIVE_RATE) {
			R42_AVG_EFFECTIVE_RATE = r42_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR42_VOLUME() {
			return R42_VOLUME;
		}

		public void setR42_VOLUME(BigDecimal r42_VOLUME) {
			R42_VOLUME = r42_VOLUME;
		}

		public Date getReport_date() {
			return report_date;
		}

		public void setReport_date(Date report_date) {
			this.report_date = report_date;
		}

		public BigDecimal getReport_version() {
			return report_version;
		}

		public void setReport_version(BigDecimal report_version) {
			this.report_version = report_version;
		}

		public Date getReportResubDate() {
			return reportResubDate;
		}

		public void setReportResubDate(Date reportResubDate) {
			this.reportResubDate = reportResubDate;
		}

		public String getReport_frequency() {
			return report_frequency;
		}

		public void setReport_frequency(String report_frequency) {
			this.report_frequency = report_frequency;
		}

		public String getReport_code() {
			return report_code;
		}

		public void setReport_code(String report_code) {
			this.report_code = report_code;
		}

		public String getReport_desc() {
			return report_desc;
		}

		public void setReport_desc(String report_desc) {
			this.report_desc = report_desc;
		}

		public String getEntity_flg() {
			return entity_flg;
		}

		public void setEntity_flg(String entity_flg) {
			this.entity_flg = entity_flg;
		}

		public String getModify_flg() {
			return modify_flg;
		}

		public void setModify_flg(String modify_flg) {
			this.modify_flg = modify_flg;
		}

		public String getDel_flg() {
			return del_flg;
		}

		public void setDel_flg(String del_flg) {
			this.del_flg = del_flg;
		}
	}

	// =========================================================
	// Inner entity: M_INT_RATES_Archival_Detail_Entity
	// =========================================================
	public static class M_INT_RATES_Archival_Detail_Entity {
		private String R11_LENDING;
		private String R11_NOMINAL_INTEREST_RATE;
		private String R11_AVG_EFFECTIVE_RATE;
		private BigDecimal R11_VOLUME;
		private String R12_LENDING;
		private String R12_NOMINAL_INTEREST_RATE;
		private String R12_AVG_EFFECTIVE_RATE;
		private BigDecimal R12_VOLUME;
		private String R13_LENDING;
		private String R13_NOMINAL_INTEREST_RATE;
		private String R13_AVG_EFFECTIVE_RATE;
		private BigDecimal R13_VOLUME;
		private String R14_LENDING;
		private String R14_NOMINAL_INTEREST_RATE;
		private String R14_AVG_EFFECTIVE_RATE;
		private BigDecimal R14_VOLUME;
		private String R15_LENDING;
		private String R15_NOMINAL_INTEREST_RATE;
		private String R15_AVG_EFFECTIVE_RATE;
		private BigDecimal R15_VOLUME;
		private String R16_LENDING;
		private String R16_NOMINAL_INTEREST_RATE;
		private String R16_AVG_EFFECTIVE_RATE;
		private BigDecimal R16_VOLUME;
		private String R17_LENDING;
		private String R17_NOMINAL_INTEREST_RATE;
		private String R17_AVG_EFFECTIVE_RATE;
		private BigDecimal R17_VOLUME;
		private String R18_LENDING;
		private String R18_NOMINAL_INTEREST_RATE;
		private String R18_AVG_EFFECTIVE_RATE;
		private BigDecimal R18_VOLUME;
		private String R19_LENDING;
		private String R19_NOMINAL_INTEREST_RATE;
		private String R19_AVG_EFFECTIVE_RATE;
		private BigDecimal R19_VOLUME;
		private String R20_LENDING;
		private String R20_NOMINAL_INTEREST_RATE;
		private String R20_AVG_EFFECTIVE_RATE;
		private BigDecimal R20_VOLUME;
		private String R21_LENDING;
		private String R21_NOMINAL_INTEREST_RATE;
		private String R21_AVG_EFFECTIVE_RATE;
		private BigDecimal R21_VOLUME;
		private String R22_LENDING;
		private String R22_NOMINAL_INTEREST_RATE;
		private String R22_AVG_EFFECTIVE_RATE;
		private BigDecimal R22_VOLUME;
		private String R23_LENDING;
		private String R23_NOMINAL_INTEREST_RATE;
		private String R23_AVG_EFFECTIVE_RATE;
		private BigDecimal R23_VOLUME;
		private String R24_LENDING;
		private String R24_NOMINAL_INTEREST_RATE;
		private String R24_AVG_EFFECTIVE_RATE;
		private BigDecimal R24_VOLUME;
		private String R25_LENDING;
		private String R25_NOMINAL_INTEREST_RATE;
		private String R25_AVG_EFFECTIVE_RATE;
		private BigDecimal R25_VOLUME;
		private String R26_LENDING;
		private String R26_NOMINAL_INTEREST_RATE;
		private String R26_AVG_EFFECTIVE_RATE;
		private BigDecimal R26_VOLUME;
		private String R27_LENDING;
		private String R27_NOMINAL_INTEREST_RATE;
		private String R27_AVG_EFFECTIVE_RATE;
		private BigDecimal R27_VOLUME;
		private String R28_LENDING;
		private String R28_NOMINAL_INTEREST_RATE;
		private String R28_AVG_EFFECTIVE_RATE;
		private BigDecimal R28_VOLUME;
		private String R29_LENDING;
		private String R29_NOMINAL_INTEREST_RATE;
		private String R29_AVG_EFFECTIVE_RATE;
		private BigDecimal R29_VOLUME;
		private String R30_LENDING;
		private String R30_NOMINAL_INTEREST_RATE;
		private String R30_AVG_EFFECTIVE_RATE;
		private BigDecimal R30_VOLUME;
		private String R31_LENDING;
		private String R31_NOMINAL_INTEREST_RATE;
		private String R31_AVG_EFFECTIVE_RATE;
		private BigDecimal R31_VOLUME;
		private String R32_LENDING;
		private String R32_NOMINAL_INTEREST_RATE;
		private String R32_AVG_EFFECTIVE_RATE;
		private BigDecimal R32_VOLUME;
		private String R33_LENDING;
		private String R33_NOMINAL_INTEREST_RATE;
		private String R33_AVG_EFFECTIVE_RATE;
		private BigDecimal R33_VOLUME;
		private String R34_LENDING;
		private String R34_NOMINAL_INTEREST_RATE;
		private String R34_AVG_EFFECTIVE_RATE;
		private BigDecimal R34_VOLUME;
		private String R35_LENDING;
		private String R35_NOMINAL_INTEREST_RATE;
		private String R35_AVG_EFFECTIVE_RATE;
		private BigDecimal R35_VOLUME;
		private String R36_LENDING;
		private String R36_NOMINAL_INTEREST_RATE;
		private String R36_AVG_EFFECTIVE_RATE;
		private BigDecimal R36_VOLUME;
		private String R37_LENDING;
		private String R37_NOMINAL_INTEREST_RATE;
		private String R37_AVG_EFFECTIVE_RATE;
		private BigDecimal R37_VOLUME;
		private String R38_LENDING;
		private String R38_NOMINAL_INTEREST_RATE;
		private String R38_AVG_EFFECTIVE_RATE;
		private BigDecimal R38_VOLUME;
		private String R39_LENDING;
		private String R39_NOMINAL_INTEREST_RATE;
		private String R39_AVG_EFFECTIVE_RATE;
		private BigDecimal R39_VOLUME;
		private String R40_LENDING;
		private String R40_NOMINAL_INTEREST_RATE;
		private String R40_AVG_EFFECTIVE_RATE;
		private BigDecimal R40_VOLUME;
		private String R41_LENDING;
		private String R41_NOMINAL_INTEREST_RATE;
		private String R41_AVG_EFFECTIVE_RATE;
		private BigDecimal R41_VOLUME;
		private String R42_LENDING;
		private String R42_NOMINAL_INTEREST_RATE;
		private String R42_AVG_EFFECTIVE_RATE;
		private BigDecimal R42_VOLUME;

		private Date report_date;
		private BigDecimal report_version;
		private Date reportResubDate;
		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		public String getR11_LENDING() {
			return R11_LENDING;
		}

		public void setR11_LENDING(String r11_LENDING) {
			R11_LENDING = r11_LENDING;
		}

		public String getR11_NOMINAL_INTEREST_RATE() {
			return R11_NOMINAL_INTEREST_RATE;
		}

		public void setR11_NOMINAL_INTEREST_RATE(String r11_NOMINAL_INTEREST_RATE) {
			R11_NOMINAL_INTEREST_RATE = r11_NOMINAL_INTEREST_RATE;
		}

		public String getR11_AVG_EFFECTIVE_RATE() {
			return R11_AVG_EFFECTIVE_RATE;
		}

		public void setR11_AVG_EFFECTIVE_RATE(String r11_AVG_EFFECTIVE_RATE) {
			R11_AVG_EFFECTIVE_RATE = r11_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR11_VOLUME() {
			return R11_VOLUME;
		}

		public void setR11_VOLUME(BigDecimal r11_VOLUME) {
			R11_VOLUME = r11_VOLUME;
		}

		public String getR12_LENDING() {
			return R12_LENDING;
		}

		public void setR12_LENDING(String r12_LENDING) {
			R12_LENDING = r12_LENDING;
		}

		public String getR12_NOMINAL_INTEREST_RATE() {
			return R12_NOMINAL_INTEREST_RATE;
		}

		public void setR12_NOMINAL_INTEREST_RATE(String r12_NOMINAL_INTEREST_RATE) {
			R12_NOMINAL_INTEREST_RATE = r12_NOMINAL_INTEREST_RATE;
		}

		public String getR12_AVG_EFFECTIVE_RATE() {
			return R12_AVG_EFFECTIVE_RATE;
		}

		public void setR12_AVG_EFFECTIVE_RATE(String r12_AVG_EFFECTIVE_RATE) {
			R12_AVG_EFFECTIVE_RATE = r12_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR12_VOLUME() {
			return R12_VOLUME;
		}

		public void setR12_VOLUME(BigDecimal r12_VOLUME) {
			R12_VOLUME = r12_VOLUME;
		}

		public String getR13_LENDING() {
			return R13_LENDING;
		}

		public void setR13_LENDING(String r13_LENDING) {
			R13_LENDING = r13_LENDING;
		}

		public String getR13_NOMINAL_INTEREST_RATE() {
			return R13_NOMINAL_INTEREST_RATE;
		}

		public void setR13_NOMINAL_INTEREST_RATE(String r13_NOMINAL_INTEREST_RATE) {
			R13_NOMINAL_INTEREST_RATE = r13_NOMINAL_INTEREST_RATE;
		}

		public String getR13_AVG_EFFECTIVE_RATE() {
			return R13_AVG_EFFECTIVE_RATE;
		}

		public void setR13_AVG_EFFECTIVE_RATE(String r13_AVG_EFFECTIVE_RATE) {
			R13_AVG_EFFECTIVE_RATE = r13_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR13_VOLUME() {
			return R13_VOLUME;
		}

		public void setR13_VOLUME(BigDecimal r13_VOLUME) {
			R13_VOLUME = r13_VOLUME;
		}

		public String getR14_LENDING() {
			return R14_LENDING;
		}

		public void setR14_LENDING(String r14_LENDING) {
			R14_LENDING = r14_LENDING;
		}

		public String getR14_NOMINAL_INTEREST_RATE() {
			return R14_NOMINAL_INTEREST_RATE;
		}

		public void setR14_NOMINAL_INTEREST_RATE(String r14_NOMINAL_INTEREST_RATE) {
			R14_NOMINAL_INTEREST_RATE = r14_NOMINAL_INTEREST_RATE;
		}

		public String getR14_AVG_EFFECTIVE_RATE() {
			return R14_AVG_EFFECTIVE_RATE;
		}

		public void setR14_AVG_EFFECTIVE_RATE(String r14_AVG_EFFECTIVE_RATE) {
			R14_AVG_EFFECTIVE_RATE = r14_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR14_VOLUME() {
			return R14_VOLUME;
		}

		public void setR14_VOLUME(BigDecimal r14_VOLUME) {
			R14_VOLUME = r14_VOLUME;
		}

		public String getR15_LENDING() {
			return R15_LENDING;
		}

		public void setR15_LENDING(String r15_LENDING) {
			R15_LENDING = r15_LENDING;
		}

		public String getR15_NOMINAL_INTEREST_RATE() {
			return R15_NOMINAL_INTEREST_RATE;
		}

		public void setR15_NOMINAL_INTEREST_RATE(String r15_NOMINAL_INTEREST_RATE) {
			R15_NOMINAL_INTEREST_RATE = r15_NOMINAL_INTEREST_RATE;
		}

		public String getR15_AVG_EFFECTIVE_RATE() {
			return R15_AVG_EFFECTIVE_RATE;
		}

		public void setR15_AVG_EFFECTIVE_RATE(String r15_AVG_EFFECTIVE_RATE) {
			R15_AVG_EFFECTIVE_RATE = r15_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR15_VOLUME() {
			return R15_VOLUME;
		}

		public void setR15_VOLUME(BigDecimal r15_VOLUME) {
			R15_VOLUME = r15_VOLUME;
		}

		public String getR16_LENDING() {
			return R16_LENDING;
		}

		public void setR16_LENDING(String r16_LENDING) {
			R16_LENDING = r16_LENDING;
		}

		public String getR16_NOMINAL_INTEREST_RATE() {
			return R16_NOMINAL_INTEREST_RATE;
		}

		public void setR16_NOMINAL_INTEREST_RATE(String r16_NOMINAL_INTEREST_RATE) {
			R16_NOMINAL_INTEREST_RATE = r16_NOMINAL_INTEREST_RATE;
		}

		public String getR16_AVG_EFFECTIVE_RATE() {
			return R16_AVG_EFFECTIVE_RATE;
		}

		public void setR16_AVG_EFFECTIVE_RATE(String r16_AVG_EFFECTIVE_RATE) {
			R16_AVG_EFFECTIVE_RATE = r16_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR16_VOLUME() {
			return R16_VOLUME;
		}

		public void setR16_VOLUME(BigDecimal r16_VOLUME) {
			R16_VOLUME = r16_VOLUME;
		}

		public String getR17_LENDING() {
			return R17_LENDING;
		}

		public void setR17_LENDING(String r17_LENDING) {
			R17_LENDING = r17_LENDING;
		}

		public String getR17_NOMINAL_INTEREST_RATE() {
			return R17_NOMINAL_INTEREST_RATE;
		}

		public void setR17_NOMINAL_INTEREST_RATE(String r17_NOMINAL_INTEREST_RATE) {
			R17_NOMINAL_INTEREST_RATE = r17_NOMINAL_INTEREST_RATE;
		}

		public String getR17_AVG_EFFECTIVE_RATE() {
			return R17_AVG_EFFECTIVE_RATE;
		}

		public void setR17_AVG_EFFECTIVE_RATE(String r17_AVG_EFFECTIVE_RATE) {
			R17_AVG_EFFECTIVE_RATE = r17_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR17_VOLUME() {
			return R17_VOLUME;
		}

		public void setR17_VOLUME(BigDecimal r17_VOLUME) {
			R17_VOLUME = r17_VOLUME;
		}

		public String getR18_LENDING() {
			return R18_LENDING;
		}

		public void setR18_LENDING(String r18_LENDING) {
			R18_LENDING = r18_LENDING;
		}

		public String getR18_NOMINAL_INTEREST_RATE() {
			return R18_NOMINAL_INTEREST_RATE;
		}

		public void setR18_NOMINAL_INTEREST_RATE(String r18_NOMINAL_INTEREST_RATE) {
			R18_NOMINAL_INTEREST_RATE = r18_NOMINAL_INTEREST_RATE;
		}

		public String getR18_AVG_EFFECTIVE_RATE() {
			return R18_AVG_EFFECTIVE_RATE;
		}

		public void setR18_AVG_EFFECTIVE_RATE(String r18_AVG_EFFECTIVE_RATE) {
			R18_AVG_EFFECTIVE_RATE = r18_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR18_VOLUME() {
			return R18_VOLUME;
		}

		public void setR18_VOLUME(BigDecimal r18_VOLUME) {
			R18_VOLUME = r18_VOLUME;
		}

		public String getR19_LENDING() {
			return R19_LENDING;
		}

		public void setR19_LENDING(String r19_LENDING) {
			R19_LENDING = r19_LENDING;
		}

		public String getR19_NOMINAL_INTEREST_RATE() {
			return R19_NOMINAL_INTEREST_RATE;
		}

		public void setR19_NOMINAL_INTEREST_RATE(String r19_NOMINAL_INTEREST_RATE) {
			R19_NOMINAL_INTEREST_RATE = r19_NOMINAL_INTEREST_RATE;
		}

		public String getR19_AVG_EFFECTIVE_RATE() {
			return R19_AVG_EFFECTIVE_RATE;
		}

		public void setR19_AVG_EFFECTIVE_RATE(String r19_AVG_EFFECTIVE_RATE) {
			R19_AVG_EFFECTIVE_RATE = r19_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR19_VOLUME() {
			return R19_VOLUME;
		}

		public void setR19_VOLUME(BigDecimal r19_VOLUME) {
			R19_VOLUME = r19_VOLUME;
		}

		public String getR20_LENDING() {
			return R20_LENDING;
		}

		public void setR20_LENDING(String r20_LENDING) {
			R20_LENDING = r20_LENDING;
		}

		public String getR20_NOMINAL_INTEREST_RATE() {
			return R20_NOMINAL_INTEREST_RATE;
		}

		public void setR20_NOMINAL_INTEREST_RATE(String r20_NOMINAL_INTEREST_RATE) {
			R20_NOMINAL_INTEREST_RATE = r20_NOMINAL_INTEREST_RATE;
		}

		public String getR20_AVG_EFFECTIVE_RATE() {
			return R20_AVG_EFFECTIVE_RATE;
		}

		public void setR20_AVG_EFFECTIVE_RATE(String r20_AVG_EFFECTIVE_RATE) {
			R20_AVG_EFFECTIVE_RATE = r20_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR20_VOLUME() {
			return R20_VOLUME;
		}

		public void setR20_VOLUME(BigDecimal r20_VOLUME) {
			R20_VOLUME = r20_VOLUME;
		}

		public String getR21_LENDING() {
			return R21_LENDING;
		}

		public void setR21_LENDING(String r21_LENDING) {
			R21_LENDING = r21_LENDING;
		}

		public String getR21_NOMINAL_INTEREST_RATE() {
			return R21_NOMINAL_INTEREST_RATE;
		}

		public void setR21_NOMINAL_INTEREST_RATE(String r21_NOMINAL_INTEREST_RATE) {
			R21_NOMINAL_INTEREST_RATE = r21_NOMINAL_INTEREST_RATE;
		}

		public String getR21_AVG_EFFECTIVE_RATE() {
			return R21_AVG_EFFECTIVE_RATE;
		}

		public void setR21_AVG_EFFECTIVE_RATE(String r21_AVG_EFFECTIVE_RATE) {
			R21_AVG_EFFECTIVE_RATE = r21_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR21_VOLUME() {
			return R21_VOLUME;
		}

		public void setR21_VOLUME(BigDecimal r21_VOLUME) {
			R21_VOLUME = r21_VOLUME;
		}

		public String getR22_LENDING() {
			return R22_LENDING;
		}

		public void setR22_LENDING(String r22_LENDING) {
			R22_LENDING = r22_LENDING;
		}

		public String getR22_NOMINAL_INTEREST_RATE() {
			return R22_NOMINAL_INTEREST_RATE;
		}

		public void setR22_NOMINAL_INTEREST_RATE(String r22_NOMINAL_INTEREST_RATE) {
			R22_NOMINAL_INTEREST_RATE = r22_NOMINAL_INTEREST_RATE;
		}

		public String getR22_AVG_EFFECTIVE_RATE() {
			return R22_AVG_EFFECTIVE_RATE;
		}

		public void setR22_AVG_EFFECTIVE_RATE(String r22_AVG_EFFECTIVE_RATE) {
			R22_AVG_EFFECTIVE_RATE = r22_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR22_VOLUME() {
			return R22_VOLUME;
		}

		public void setR22_VOLUME(BigDecimal r22_VOLUME) {
			R22_VOLUME = r22_VOLUME;
		}

		public String getR23_LENDING() {
			return R23_LENDING;
		}

		public void setR23_LENDING(String r23_LENDING) {
			R23_LENDING = r23_LENDING;
		}

		public String getR23_NOMINAL_INTEREST_RATE() {
			return R23_NOMINAL_INTEREST_RATE;
		}

		public void setR23_NOMINAL_INTEREST_RATE(String r23_NOMINAL_INTEREST_RATE) {
			R23_NOMINAL_INTEREST_RATE = r23_NOMINAL_INTEREST_RATE;
		}

		public String getR23_AVG_EFFECTIVE_RATE() {
			return R23_AVG_EFFECTIVE_RATE;
		}

		public void setR23_AVG_EFFECTIVE_RATE(String r23_AVG_EFFECTIVE_RATE) {
			R23_AVG_EFFECTIVE_RATE = r23_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR23_VOLUME() {
			return R23_VOLUME;
		}

		public void setR23_VOLUME(BigDecimal r23_VOLUME) {
			R23_VOLUME = r23_VOLUME;
		}

		public String getR24_LENDING() {
			return R24_LENDING;
		}

		public void setR24_LENDING(String r24_LENDING) {
			R24_LENDING = r24_LENDING;
		}

		public String getR24_NOMINAL_INTEREST_RATE() {
			return R24_NOMINAL_INTEREST_RATE;
		}

		public void setR24_NOMINAL_INTEREST_RATE(String r24_NOMINAL_INTEREST_RATE) {
			R24_NOMINAL_INTEREST_RATE = r24_NOMINAL_INTEREST_RATE;
		}

		public String getR24_AVG_EFFECTIVE_RATE() {
			return R24_AVG_EFFECTIVE_RATE;
		}

		public void setR24_AVG_EFFECTIVE_RATE(String r24_AVG_EFFECTIVE_RATE) {
			R24_AVG_EFFECTIVE_RATE = r24_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR24_VOLUME() {
			return R24_VOLUME;
		}

		public void setR24_VOLUME(BigDecimal r24_VOLUME) {
			R24_VOLUME = r24_VOLUME;
		}

		public String getR25_LENDING() {
			return R25_LENDING;
		}

		public void setR25_LENDING(String r25_LENDING) {
			R25_LENDING = r25_LENDING;
		}

		public String getR25_NOMINAL_INTEREST_RATE() {
			return R25_NOMINAL_INTEREST_RATE;
		}

		public void setR25_NOMINAL_INTEREST_RATE(String r25_NOMINAL_INTEREST_RATE) {
			R25_NOMINAL_INTEREST_RATE = r25_NOMINAL_INTEREST_RATE;
		}

		public String getR25_AVG_EFFECTIVE_RATE() {
			return R25_AVG_EFFECTIVE_RATE;
		}

		public void setR25_AVG_EFFECTIVE_RATE(String r25_AVG_EFFECTIVE_RATE) {
			R25_AVG_EFFECTIVE_RATE = r25_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR25_VOLUME() {
			return R25_VOLUME;
		}

		public void setR25_VOLUME(BigDecimal r25_VOLUME) {
			R25_VOLUME = r25_VOLUME;
		}

		public String getR26_LENDING() {
			return R26_LENDING;
		}

		public void setR26_LENDING(String r26_LENDING) {
			R26_LENDING = r26_LENDING;
		}

		public String getR26_NOMINAL_INTEREST_RATE() {
			return R26_NOMINAL_INTEREST_RATE;
		}

		public void setR26_NOMINAL_INTEREST_RATE(String r26_NOMINAL_INTEREST_RATE) {
			R26_NOMINAL_INTEREST_RATE = r26_NOMINAL_INTEREST_RATE;
		}

		public String getR26_AVG_EFFECTIVE_RATE() {
			return R26_AVG_EFFECTIVE_RATE;
		}

		public void setR26_AVG_EFFECTIVE_RATE(String r26_AVG_EFFECTIVE_RATE) {
			R26_AVG_EFFECTIVE_RATE = r26_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR26_VOLUME() {
			return R26_VOLUME;
		}

		public void setR26_VOLUME(BigDecimal r26_VOLUME) {
			R26_VOLUME = r26_VOLUME;
		}

		public String getR27_LENDING() {
			return R27_LENDING;
		}

		public void setR27_LENDING(String r27_LENDING) {
			R27_LENDING = r27_LENDING;
		}

		public String getR27_NOMINAL_INTEREST_RATE() {
			return R27_NOMINAL_INTEREST_RATE;
		}

		public void setR27_NOMINAL_INTEREST_RATE(String r27_NOMINAL_INTEREST_RATE) {
			R27_NOMINAL_INTEREST_RATE = r27_NOMINAL_INTEREST_RATE;
		}

		public String getR27_AVG_EFFECTIVE_RATE() {
			return R27_AVG_EFFECTIVE_RATE;
		}

		public void setR27_AVG_EFFECTIVE_RATE(String r27_AVG_EFFECTIVE_RATE) {
			R27_AVG_EFFECTIVE_RATE = r27_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR27_VOLUME() {
			return R27_VOLUME;
		}

		public void setR27_VOLUME(BigDecimal r27_VOLUME) {
			R27_VOLUME = r27_VOLUME;
		}

		public String getR28_LENDING() {
			return R28_LENDING;
		}

		public void setR28_LENDING(String r28_LENDING) {
			R28_LENDING = r28_LENDING;
		}

		public String getR28_NOMINAL_INTEREST_RATE() {
			return R28_NOMINAL_INTEREST_RATE;
		}

		public void setR28_NOMINAL_INTEREST_RATE(String r28_NOMINAL_INTEREST_RATE) {
			R28_NOMINAL_INTEREST_RATE = r28_NOMINAL_INTEREST_RATE;
		}

		public String getR28_AVG_EFFECTIVE_RATE() {
			return R28_AVG_EFFECTIVE_RATE;
		}

		public void setR28_AVG_EFFECTIVE_RATE(String r28_AVG_EFFECTIVE_RATE) {
			R28_AVG_EFFECTIVE_RATE = r28_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR28_VOLUME() {
			return R28_VOLUME;
		}

		public void setR28_VOLUME(BigDecimal r28_VOLUME) {
			R28_VOLUME = r28_VOLUME;
		}

		public String getR29_LENDING() {
			return R29_LENDING;
		}

		public void setR29_LENDING(String r29_LENDING) {
			R29_LENDING = r29_LENDING;
		}

		public String getR29_NOMINAL_INTEREST_RATE() {
			return R29_NOMINAL_INTEREST_RATE;
		}

		public void setR29_NOMINAL_INTEREST_RATE(String r29_NOMINAL_INTEREST_RATE) {
			R29_NOMINAL_INTEREST_RATE = r29_NOMINAL_INTEREST_RATE;
		}

		public String getR29_AVG_EFFECTIVE_RATE() {
			return R29_AVG_EFFECTIVE_RATE;
		}

		public void setR29_AVG_EFFECTIVE_RATE(String r29_AVG_EFFECTIVE_RATE) {
			R29_AVG_EFFECTIVE_RATE = r29_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR29_VOLUME() {
			return R29_VOLUME;
		}

		public void setR29_VOLUME(BigDecimal r29_VOLUME) {
			R29_VOLUME = r29_VOLUME;
		}

		public String getR30_LENDING() {
			return R30_LENDING;
		}

		public void setR30_LENDING(String r30_LENDING) {
			R30_LENDING = r30_LENDING;
		}

		public String getR30_NOMINAL_INTEREST_RATE() {
			return R30_NOMINAL_INTEREST_RATE;
		}

		public void setR30_NOMINAL_INTEREST_RATE(String r30_NOMINAL_INTEREST_RATE) {
			R30_NOMINAL_INTEREST_RATE = r30_NOMINAL_INTEREST_RATE;
		}

		public String getR30_AVG_EFFECTIVE_RATE() {
			return R30_AVG_EFFECTIVE_RATE;
		}

		public void setR30_AVG_EFFECTIVE_RATE(String r30_AVG_EFFECTIVE_RATE) {
			R30_AVG_EFFECTIVE_RATE = r30_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR30_VOLUME() {
			return R30_VOLUME;
		}

		public void setR30_VOLUME(BigDecimal r30_VOLUME) {
			R30_VOLUME = r30_VOLUME;
		}

		public String getR31_LENDING() {
			return R31_LENDING;
		}

		public void setR31_LENDING(String r31_LENDING) {
			R31_LENDING = r31_LENDING;
		}

		public String getR31_NOMINAL_INTEREST_RATE() {
			return R31_NOMINAL_INTEREST_RATE;
		}

		public void setR31_NOMINAL_INTEREST_RATE(String r31_NOMINAL_INTEREST_RATE) {
			R31_NOMINAL_INTEREST_RATE = r31_NOMINAL_INTEREST_RATE;
		}

		public String getR31_AVG_EFFECTIVE_RATE() {
			return R31_AVG_EFFECTIVE_RATE;
		}

		public void setR31_AVG_EFFECTIVE_RATE(String r31_AVG_EFFECTIVE_RATE) {
			R31_AVG_EFFECTIVE_RATE = r31_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR31_VOLUME() {
			return R31_VOLUME;
		}

		public void setR31_VOLUME(BigDecimal r31_VOLUME) {
			R31_VOLUME = r31_VOLUME;
		}

		public String getR32_LENDING() {
			return R32_LENDING;
		}

		public void setR32_LENDING(String r32_LENDING) {
			R32_LENDING = r32_LENDING;
		}

		public String getR32_NOMINAL_INTEREST_RATE() {
			return R32_NOMINAL_INTEREST_RATE;
		}

		public void setR32_NOMINAL_INTEREST_RATE(String r32_NOMINAL_INTEREST_RATE) {
			R32_NOMINAL_INTEREST_RATE = r32_NOMINAL_INTEREST_RATE;
		}

		public String getR32_AVG_EFFECTIVE_RATE() {
			return R32_AVG_EFFECTIVE_RATE;
		}

		public void setR32_AVG_EFFECTIVE_RATE(String r32_AVG_EFFECTIVE_RATE) {
			R32_AVG_EFFECTIVE_RATE = r32_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR32_VOLUME() {
			return R32_VOLUME;
		}

		public void setR32_VOLUME(BigDecimal r32_VOLUME) {
			R32_VOLUME = r32_VOLUME;
		}

		public String getR33_LENDING() {
			return R33_LENDING;
		}

		public void setR33_LENDING(String r33_LENDING) {
			R33_LENDING = r33_LENDING;
		}

		public String getR33_NOMINAL_INTEREST_RATE() {
			return R33_NOMINAL_INTEREST_RATE;
		}

		public void setR33_NOMINAL_INTEREST_RATE(String r33_NOMINAL_INTEREST_RATE) {
			R33_NOMINAL_INTEREST_RATE = r33_NOMINAL_INTEREST_RATE;
		}

		public String getR33_AVG_EFFECTIVE_RATE() {
			return R33_AVG_EFFECTIVE_RATE;
		}

		public void setR33_AVG_EFFECTIVE_RATE(String r33_AVG_EFFECTIVE_RATE) {
			R33_AVG_EFFECTIVE_RATE = r33_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR33_VOLUME() {
			return R33_VOLUME;
		}

		public void setR33_VOLUME(BigDecimal r33_VOLUME) {
			R33_VOLUME = r33_VOLUME;
		}

		public String getR34_LENDING() {
			return R34_LENDING;
		}

		public void setR34_LENDING(String r34_LENDING) {
			R34_LENDING = r34_LENDING;
		}

		public String getR34_NOMINAL_INTEREST_RATE() {
			return R34_NOMINAL_INTEREST_RATE;
		}

		public void setR34_NOMINAL_INTEREST_RATE(String r34_NOMINAL_INTEREST_RATE) {
			R34_NOMINAL_INTEREST_RATE = r34_NOMINAL_INTEREST_RATE;
		}

		public String getR34_AVG_EFFECTIVE_RATE() {
			return R34_AVG_EFFECTIVE_RATE;
		}

		public void setR34_AVG_EFFECTIVE_RATE(String r34_AVG_EFFECTIVE_RATE) {
			R34_AVG_EFFECTIVE_RATE = r34_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR34_VOLUME() {
			return R34_VOLUME;
		}

		public void setR34_VOLUME(BigDecimal r34_VOLUME) {
			R34_VOLUME = r34_VOLUME;
		}

		public String getR35_LENDING() {
			return R35_LENDING;
		}

		public void setR35_LENDING(String r35_LENDING) {
			R35_LENDING = r35_LENDING;
		}

		public String getR35_NOMINAL_INTEREST_RATE() {
			return R35_NOMINAL_INTEREST_RATE;
		}

		public void setR35_NOMINAL_INTEREST_RATE(String r35_NOMINAL_INTEREST_RATE) {
			R35_NOMINAL_INTEREST_RATE = r35_NOMINAL_INTEREST_RATE;
		}

		public String getR35_AVG_EFFECTIVE_RATE() {
			return R35_AVG_EFFECTIVE_RATE;
		}

		public void setR35_AVG_EFFECTIVE_RATE(String r35_AVG_EFFECTIVE_RATE) {
			R35_AVG_EFFECTIVE_RATE = r35_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR35_VOLUME() {
			return R35_VOLUME;
		}

		public void setR35_VOLUME(BigDecimal r35_VOLUME) {
			R35_VOLUME = r35_VOLUME;
		}

		public String getR36_LENDING() {
			return R36_LENDING;
		}

		public void setR36_LENDING(String r36_LENDING) {
			R36_LENDING = r36_LENDING;
		}

		public String getR36_NOMINAL_INTEREST_RATE() {
			return R36_NOMINAL_INTEREST_RATE;
		}

		public void setR36_NOMINAL_INTEREST_RATE(String r36_NOMINAL_INTEREST_RATE) {
			R36_NOMINAL_INTEREST_RATE = r36_NOMINAL_INTEREST_RATE;
		}

		public String getR36_AVG_EFFECTIVE_RATE() {
			return R36_AVG_EFFECTIVE_RATE;
		}

		public void setR36_AVG_EFFECTIVE_RATE(String r36_AVG_EFFECTIVE_RATE) {
			R36_AVG_EFFECTIVE_RATE = r36_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR36_VOLUME() {
			return R36_VOLUME;
		}

		public void setR36_VOLUME(BigDecimal r36_VOLUME) {
			R36_VOLUME = r36_VOLUME;
		}

		public String getR37_LENDING() {
			return R37_LENDING;
		}

		public void setR37_LENDING(String r37_LENDING) {
			R37_LENDING = r37_LENDING;
		}

		public String getR37_NOMINAL_INTEREST_RATE() {
			return R37_NOMINAL_INTEREST_RATE;
		}

		public void setR37_NOMINAL_INTEREST_RATE(String r37_NOMINAL_INTEREST_RATE) {
			R37_NOMINAL_INTEREST_RATE = r37_NOMINAL_INTEREST_RATE;
		}

		public String getR37_AVG_EFFECTIVE_RATE() {
			return R37_AVG_EFFECTIVE_RATE;
		}

		public void setR37_AVG_EFFECTIVE_RATE(String r37_AVG_EFFECTIVE_RATE) {
			R37_AVG_EFFECTIVE_RATE = r37_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR37_VOLUME() {
			return R37_VOLUME;
		}

		public void setR37_VOLUME(BigDecimal r37_VOLUME) {
			R37_VOLUME = r37_VOLUME;
		}

		public String getR38_LENDING() {
			return R38_LENDING;
		}

		public void setR38_LENDING(String r38_LENDING) {
			R38_LENDING = r38_LENDING;
		}

		public String getR38_NOMINAL_INTEREST_RATE() {
			return R38_NOMINAL_INTEREST_RATE;
		}

		public void setR38_NOMINAL_INTEREST_RATE(String r38_NOMINAL_INTEREST_RATE) {
			R38_NOMINAL_INTEREST_RATE = r38_NOMINAL_INTEREST_RATE;
		}

		public String getR38_AVG_EFFECTIVE_RATE() {
			return R38_AVG_EFFECTIVE_RATE;
		}

		public void setR38_AVG_EFFECTIVE_RATE(String r38_AVG_EFFECTIVE_RATE) {
			R38_AVG_EFFECTIVE_RATE = r38_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR38_VOLUME() {
			return R38_VOLUME;
		}

		public void setR38_VOLUME(BigDecimal r38_VOLUME) {
			R38_VOLUME = r38_VOLUME;
		}

		public String getR39_LENDING() {
			return R39_LENDING;
		}

		public void setR39_LENDING(String r39_LENDING) {
			R39_LENDING = r39_LENDING;
		}

		public String getR39_NOMINAL_INTEREST_RATE() {
			return R39_NOMINAL_INTEREST_RATE;
		}

		public void setR39_NOMINAL_INTEREST_RATE(String r39_NOMINAL_INTEREST_RATE) {
			R39_NOMINAL_INTEREST_RATE = r39_NOMINAL_INTEREST_RATE;
		}

		public String getR39_AVG_EFFECTIVE_RATE() {
			return R39_AVG_EFFECTIVE_RATE;
		}

		public void setR39_AVG_EFFECTIVE_RATE(String r39_AVG_EFFECTIVE_RATE) {
			R39_AVG_EFFECTIVE_RATE = r39_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR39_VOLUME() {
			return R39_VOLUME;
		}

		public void setR39_VOLUME(BigDecimal r39_VOLUME) {
			R39_VOLUME = r39_VOLUME;
		}

		public String getR40_LENDING() {
			return R40_LENDING;
		}

		public void setR40_LENDING(String r40_LENDING) {
			R40_LENDING = r40_LENDING;
		}

		public String getR40_NOMINAL_INTEREST_RATE() {
			return R40_NOMINAL_INTEREST_RATE;
		}

		public void setR40_NOMINAL_INTEREST_RATE(String r40_NOMINAL_INTEREST_RATE) {
			R40_NOMINAL_INTEREST_RATE = r40_NOMINAL_INTEREST_RATE;
		}

		public String getR40_AVG_EFFECTIVE_RATE() {
			return R40_AVG_EFFECTIVE_RATE;
		}

		public void setR40_AVG_EFFECTIVE_RATE(String r40_AVG_EFFECTIVE_RATE) {
			R40_AVG_EFFECTIVE_RATE = r40_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR40_VOLUME() {
			return R40_VOLUME;
		}

		public void setR40_VOLUME(BigDecimal r40_VOLUME) {
			R40_VOLUME = r40_VOLUME;
		}

		public String getR41_LENDING() {
			return R41_LENDING;
		}

		public void setR41_LENDING(String r41_LENDING) {
			R41_LENDING = r41_LENDING;
		}

		public String getR41_NOMINAL_INTEREST_RATE() {
			return R41_NOMINAL_INTEREST_RATE;
		}

		public void setR41_NOMINAL_INTEREST_RATE(String r41_NOMINAL_INTEREST_RATE) {
			R41_NOMINAL_INTEREST_RATE = r41_NOMINAL_INTEREST_RATE;
		}

		public String getR41_AVG_EFFECTIVE_RATE() {
			return R41_AVG_EFFECTIVE_RATE;
		}

		public void setR41_AVG_EFFECTIVE_RATE(String r41_AVG_EFFECTIVE_RATE) {
			R41_AVG_EFFECTIVE_RATE = r41_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR41_VOLUME() {
			return R41_VOLUME;
		}

		public void setR41_VOLUME(BigDecimal r41_VOLUME) {
			R41_VOLUME = r41_VOLUME;
		}

		public String getR42_LENDING() {
			return R42_LENDING;
		}

		public void setR42_LENDING(String r42_LENDING) {
			R42_LENDING = r42_LENDING;
		}

		public String getR42_NOMINAL_INTEREST_RATE() {
			return R42_NOMINAL_INTEREST_RATE;
		}

		public void setR42_NOMINAL_INTEREST_RATE(String r42_NOMINAL_INTEREST_RATE) {
			R42_NOMINAL_INTEREST_RATE = r42_NOMINAL_INTEREST_RATE;
		}

		public String getR42_AVG_EFFECTIVE_RATE() {
			return R42_AVG_EFFECTIVE_RATE;
		}

		public void setR42_AVG_EFFECTIVE_RATE(String r42_AVG_EFFECTIVE_RATE) {
			R42_AVG_EFFECTIVE_RATE = r42_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR42_VOLUME() {
			return R42_VOLUME;
		}

		public void setR42_VOLUME(BigDecimal r42_VOLUME) {
			R42_VOLUME = r42_VOLUME;
		}

		public Date getReport_date() {
			return report_date;
		}

		public void setReport_date(Date report_date) {
			this.report_date = report_date;
		}

		public BigDecimal getReport_version() {
			return report_version;
		}

		public void setReport_version(BigDecimal report_version) {
			this.report_version = report_version;
		}

		public Date getReportResubDate() {
			return reportResubDate;
		}

		public void setReportResubDate(Date reportResubDate) {
			this.reportResubDate = reportResubDate;
		}

		public String getReport_frequency() {
			return report_frequency;
		}

		public void setReport_frequency(String report_frequency) {
			this.report_frequency = report_frequency;
		}

		public String getReport_code() {
			return report_code;
		}

		public void setReport_code(String report_code) {
			this.report_code = report_code;
		}

		public String getReport_desc() {
			return report_desc;
		}

		public void setReport_desc(String report_desc) {
			this.report_desc = report_desc;
		}

		public String getEntity_flg() {
			return entity_flg;
		}

		public void setEntity_flg(String entity_flg) {
			this.entity_flg = entity_flg;
		}

		public String getModify_flg() {
			return modify_flg;
		}

		public void setModify_flg(String modify_flg) {
			this.modify_flg = modify_flg;
		}

		public String getDel_flg() {
			return del_flg;
		}

		public void setDel_flg(String del_flg) {
			this.del_flg = del_flg;
		}
	}

	// =========================================================
	// Inner entity: M_INT_RATES_RESUB_Summary_Entity
	// =========================================================
	public static class M_INT_RATES_RESUB_Summary_Entity {
		private String R11_LENDING;
		private String R11_NOMINAL_INTEREST_RATE;
		private String R11_AVG_EFFECTIVE_RATE;
		private BigDecimal R11_VOLUME;
		private String R12_LENDING;
		private String R12_NOMINAL_INTEREST_RATE;
		private String R12_AVG_EFFECTIVE_RATE;
		private BigDecimal R12_VOLUME;
		private String R13_LENDING;
		private String R13_NOMINAL_INTEREST_RATE;
		private String R13_AVG_EFFECTIVE_RATE;
		private BigDecimal R13_VOLUME;
		private String R14_LENDING;
		private String R14_NOMINAL_INTEREST_RATE;
		private String R14_AVG_EFFECTIVE_RATE;
		private BigDecimal R14_VOLUME;
		private String R15_LENDING;
		private String R15_NOMINAL_INTEREST_RATE;
		private String R15_AVG_EFFECTIVE_RATE;
		private BigDecimal R15_VOLUME;
		private String R16_LENDING;
		private String R16_NOMINAL_INTEREST_RATE;
		private String R16_AVG_EFFECTIVE_RATE;
		private BigDecimal R16_VOLUME;
		private String R17_LENDING;
		private String R17_NOMINAL_INTEREST_RATE;
		private String R17_AVG_EFFECTIVE_RATE;
		private BigDecimal R17_VOLUME;
		private String R18_LENDING;
		private String R18_NOMINAL_INTEREST_RATE;
		private String R18_AVG_EFFECTIVE_RATE;
		private BigDecimal R18_VOLUME;
		private String R19_LENDING;
		private String R19_NOMINAL_INTEREST_RATE;
		private String R19_AVG_EFFECTIVE_RATE;
		private BigDecimal R19_VOLUME;
		private String R20_LENDING;
		private String R20_NOMINAL_INTEREST_RATE;
		private String R20_AVG_EFFECTIVE_RATE;
		private BigDecimal R20_VOLUME;
		private String R21_LENDING;
		private String R21_NOMINAL_INTEREST_RATE;
		private String R21_AVG_EFFECTIVE_RATE;
		private BigDecimal R21_VOLUME;
		private String R22_LENDING;
		private String R22_NOMINAL_INTEREST_RATE;
		private String R22_AVG_EFFECTIVE_RATE;
		private BigDecimal R22_VOLUME;
		private String R23_LENDING;
		private String R23_NOMINAL_INTEREST_RATE;
		private String R23_AVG_EFFECTIVE_RATE;
		private BigDecimal R23_VOLUME;
		private String R24_LENDING;
		private String R24_NOMINAL_INTEREST_RATE;
		private String R24_AVG_EFFECTIVE_RATE;
		private BigDecimal R24_VOLUME;
		private String R25_LENDING;
		private String R25_NOMINAL_INTEREST_RATE;
		private String R25_AVG_EFFECTIVE_RATE;
		private BigDecimal R25_VOLUME;
		private String R26_LENDING;
		private String R26_NOMINAL_INTEREST_RATE;
		private String R26_AVG_EFFECTIVE_RATE;
		private BigDecimal R26_VOLUME;
		private String R27_LENDING;
		private String R27_NOMINAL_INTEREST_RATE;
		private String R27_AVG_EFFECTIVE_RATE;
		private BigDecimal R27_VOLUME;
		private String R28_LENDING;
		private String R28_NOMINAL_INTEREST_RATE;
		private String R28_AVG_EFFECTIVE_RATE;
		private BigDecimal R28_VOLUME;
		private String R29_LENDING;
		private String R29_NOMINAL_INTEREST_RATE;
		private String R29_AVG_EFFECTIVE_RATE;
		private BigDecimal R29_VOLUME;
		private String R30_LENDING;
		private String R30_NOMINAL_INTEREST_RATE;
		private String R30_AVG_EFFECTIVE_RATE;
		private BigDecimal R30_VOLUME;
		private String R31_LENDING;
		private String R31_NOMINAL_INTEREST_RATE;
		private String R31_AVG_EFFECTIVE_RATE;
		private BigDecimal R31_VOLUME;
		private String R32_LENDING;
		private String R32_NOMINAL_INTEREST_RATE;
		private String R32_AVG_EFFECTIVE_RATE;
		private BigDecimal R32_VOLUME;
		private String R33_LENDING;
		private String R33_NOMINAL_INTEREST_RATE;
		private String R33_AVG_EFFECTIVE_RATE;
		private BigDecimal R33_VOLUME;
		private String R34_LENDING;
		private String R34_NOMINAL_INTEREST_RATE;
		private String R34_AVG_EFFECTIVE_RATE;
		private BigDecimal R34_VOLUME;
		private String R35_LENDING;
		private String R35_NOMINAL_INTEREST_RATE;
		private String R35_AVG_EFFECTIVE_RATE;
		private BigDecimal R35_VOLUME;
		private String R36_LENDING;
		private String R36_NOMINAL_INTEREST_RATE;
		private String R36_AVG_EFFECTIVE_RATE;
		private BigDecimal R36_VOLUME;
		private String R37_LENDING;
		private String R37_NOMINAL_INTEREST_RATE;
		private String R37_AVG_EFFECTIVE_RATE;
		private BigDecimal R37_VOLUME;
		private String R38_LENDING;
		private String R38_NOMINAL_INTEREST_RATE;
		private String R38_AVG_EFFECTIVE_RATE;
		private BigDecimal R38_VOLUME;
		private String R39_LENDING;
		private String R39_NOMINAL_INTEREST_RATE;
		private String R39_AVG_EFFECTIVE_RATE;
		private BigDecimal R39_VOLUME;
		private String R40_LENDING;
		private String R40_NOMINAL_INTEREST_RATE;
		private String R40_AVG_EFFECTIVE_RATE;
		private BigDecimal R40_VOLUME;
		private String R41_LENDING;
		private String R41_NOMINAL_INTEREST_RATE;
		private String R41_AVG_EFFECTIVE_RATE;
		private BigDecimal R41_VOLUME;
		private String R42_LENDING;
		private String R42_NOMINAL_INTEREST_RATE;
		private String R42_AVG_EFFECTIVE_RATE;
		private BigDecimal R42_VOLUME;

		private Date report_date;
		private BigDecimal report_version;
		private Date reportResubDate;
		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		public String getR11_LENDING() {
			return R11_LENDING;
		}

		public void setR11_LENDING(String r11_LENDING) {
			R11_LENDING = r11_LENDING;
		}

		public String getR11_NOMINAL_INTEREST_RATE() {
			return R11_NOMINAL_INTEREST_RATE;
		}

		public void setR11_NOMINAL_INTEREST_RATE(String r11_NOMINAL_INTEREST_RATE) {
			R11_NOMINAL_INTEREST_RATE = r11_NOMINAL_INTEREST_RATE;
		}

		public String getR11_AVG_EFFECTIVE_RATE() {
			return R11_AVG_EFFECTIVE_RATE;
		}

		public void setR11_AVG_EFFECTIVE_RATE(String r11_AVG_EFFECTIVE_RATE) {
			R11_AVG_EFFECTIVE_RATE = r11_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR11_VOLUME() {
			return R11_VOLUME;
		}

		public void setR11_VOLUME(BigDecimal r11_VOLUME) {
			R11_VOLUME = r11_VOLUME;
		}

		public String getR12_LENDING() {
			return R12_LENDING;
		}

		public void setR12_LENDING(String r12_LENDING) {
			R12_LENDING = r12_LENDING;
		}

		public String getR12_NOMINAL_INTEREST_RATE() {
			return R12_NOMINAL_INTEREST_RATE;
		}

		public void setR12_NOMINAL_INTEREST_RATE(String r12_NOMINAL_INTEREST_RATE) {
			R12_NOMINAL_INTEREST_RATE = r12_NOMINAL_INTEREST_RATE;
		}

		public String getR12_AVG_EFFECTIVE_RATE() {
			return R12_AVG_EFFECTIVE_RATE;
		}

		public void setR12_AVG_EFFECTIVE_RATE(String r12_AVG_EFFECTIVE_RATE) {
			R12_AVG_EFFECTIVE_RATE = r12_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR12_VOLUME() {
			return R12_VOLUME;
		}

		public void setR12_VOLUME(BigDecimal r12_VOLUME) {
			R12_VOLUME = r12_VOLUME;
		}

		public String getR13_LENDING() {
			return R13_LENDING;
		}

		public void setR13_LENDING(String r13_LENDING) {
			R13_LENDING = r13_LENDING;
		}

		public String getR13_NOMINAL_INTEREST_RATE() {
			return R13_NOMINAL_INTEREST_RATE;
		}

		public void setR13_NOMINAL_INTEREST_RATE(String r13_NOMINAL_INTEREST_RATE) {
			R13_NOMINAL_INTEREST_RATE = r13_NOMINAL_INTEREST_RATE;
		}

		public String getR13_AVG_EFFECTIVE_RATE() {
			return R13_AVG_EFFECTIVE_RATE;
		}

		public void setR13_AVG_EFFECTIVE_RATE(String r13_AVG_EFFECTIVE_RATE) {
			R13_AVG_EFFECTIVE_RATE = r13_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR13_VOLUME() {
			return R13_VOLUME;
		}

		public void setR13_VOLUME(BigDecimal r13_VOLUME) {
			R13_VOLUME = r13_VOLUME;
		}

		public String getR14_LENDING() {
			return R14_LENDING;
		}

		public void setR14_LENDING(String r14_LENDING) {
			R14_LENDING = r14_LENDING;
		}

		public String getR14_NOMINAL_INTEREST_RATE() {
			return R14_NOMINAL_INTEREST_RATE;
		}

		public void setR14_NOMINAL_INTEREST_RATE(String r14_NOMINAL_INTEREST_RATE) {
			R14_NOMINAL_INTEREST_RATE = r14_NOMINAL_INTEREST_RATE;
		}

		public String getR14_AVG_EFFECTIVE_RATE() {
			return R14_AVG_EFFECTIVE_RATE;
		}

		public void setR14_AVG_EFFECTIVE_RATE(String r14_AVG_EFFECTIVE_RATE) {
			R14_AVG_EFFECTIVE_RATE = r14_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR14_VOLUME() {
			return R14_VOLUME;
		}

		public void setR14_VOLUME(BigDecimal r14_VOLUME) {
			R14_VOLUME = r14_VOLUME;
		}

		public String getR15_LENDING() {
			return R15_LENDING;
		}

		public void setR15_LENDING(String r15_LENDING) {
			R15_LENDING = r15_LENDING;
		}

		public String getR15_NOMINAL_INTEREST_RATE() {
			return R15_NOMINAL_INTEREST_RATE;
		}

		public void setR15_NOMINAL_INTEREST_RATE(String r15_NOMINAL_INTEREST_RATE) {
			R15_NOMINAL_INTEREST_RATE = r15_NOMINAL_INTEREST_RATE;
		}

		public String getR15_AVG_EFFECTIVE_RATE() {
			return R15_AVG_EFFECTIVE_RATE;
		}

		public void setR15_AVG_EFFECTIVE_RATE(String r15_AVG_EFFECTIVE_RATE) {
			R15_AVG_EFFECTIVE_RATE = r15_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR15_VOLUME() {
			return R15_VOLUME;
		}

		public void setR15_VOLUME(BigDecimal r15_VOLUME) {
			R15_VOLUME = r15_VOLUME;
		}

		public String getR16_LENDING() {
			return R16_LENDING;
		}

		public void setR16_LENDING(String r16_LENDING) {
			R16_LENDING = r16_LENDING;
		}

		public String getR16_NOMINAL_INTEREST_RATE() {
			return R16_NOMINAL_INTEREST_RATE;
		}

		public void setR16_NOMINAL_INTEREST_RATE(String r16_NOMINAL_INTEREST_RATE) {
			R16_NOMINAL_INTEREST_RATE = r16_NOMINAL_INTEREST_RATE;
		}

		public String getR16_AVG_EFFECTIVE_RATE() {
			return R16_AVG_EFFECTIVE_RATE;
		}

		public void setR16_AVG_EFFECTIVE_RATE(String r16_AVG_EFFECTIVE_RATE) {
			R16_AVG_EFFECTIVE_RATE = r16_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR16_VOLUME() {
			return R16_VOLUME;
		}

		public void setR16_VOLUME(BigDecimal r16_VOLUME) {
			R16_VOLUME = r16_VOLUME;
		}

		public String getR17_LENDING() {
			return R17_LENDING;
		}

		public void setR17_LENDING(String r17_LENDING) {
			R17_LENDING = r17_LENDING;
		}

		public String getR17_NOMINAL_INTEREST_RATE() {
			return R17_NOMINAL_INTEREST_RATE;
		}

		public void setR17_NOMINAL_INTEREST_RATE(String r17_NOMINAL_INTEREST_RATE) {
			R17_NOMINAL_INTEREST_RATE = r17_NOMINAL_INTEREST_RATE;
		}

		public String getR17_AVG_EFFECTIVE_RATE() {
			return R17_AVG_EFFECTIVE_RATE;
		}

		public void setR17_AVG_EFFECTIVE_RATE(String r17_AVG_EFFECTIVE_RATE) {
			R17_AVG_EFFECTIVE_RATE = r17_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR17_VOLUME() {
			return R17_VOLUME;
		}

		public void setR17_VOLUME(BigDecimal r17_VOLUME) {
			R17_VOLUME = r17_VOLUME;
		}

		public String getR18_LENDING() {
			return R18_LENDING;
		}

		public void setR18_LENDING(String r18_LENDING) {
			R18_LENDING = r18_LENDING;
		}

		public String getR18_NOMINAL_INTEREST_RATE() {
			return R18_NOMINAL_INTEREST_RATE;
		}

		public void setR18_NOMINAL_INTEREST_RATE(String r18_NOMINAL_INTEREST_RATE) {
			R18_NOMINAL_INTEREST_RATE = r18_NOMINAL_INTEREST_RATE;
		}

		public String getR18_AVG_EFFECTIVE_RATE() {
			return R18_AVG_EFFECTIVE_RATE;
		}

		public void setR18_AVG_EFFECTIVE_RATE(String r18_AVG_EFFECTIVE_RATE) {
			R18_AVG_EFFECTIVE_RATE = r18_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR18_VOLUME() {
			return R18_VOLUME;
		}

		public void setR18_VOLUME(BigDecimal r18_VOLUME) {
			R18_VOLUME = r18_VOLUME;
		}

		public String getR19_LENDING() {
			return R19_LENDING;
		}

		public void setR19_LENDING(String r19_LENDING) {
			R19_LENDING = r19_LENDING;
		}

		public String getR19_NOMINAL_INTEREST_RATE() {
			return R19_NOMINAL_INTEREST_RATE;
		}

		public void setR19_NOMINAL_INTEREST_RATE(String r19_NOMINAL_INTEREST_RATE) {
			R19_NOMINAL_INTEREST_RATE = r19_NOMINAL_INTEREST_RATE;
		}

		public String getR19_AVG_EFFECTIVE_RATE() {
			return R19_AVG_EFFECTIVE_RATE;
		}

		public void setR19_AVG_EFFECTIVE_RATE(String r19_AVG_EFFECTIVE_RATE) {
			R19_AVG_EFFECTIVE_RATE = r19_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR19_VOLUME() {
			return R19_VOLUME;
		}

		public void setR19_VOLUME(BigDecimal r19_VOLUME) {
			R19_VOLUME = r19_VOLUME;
		}

		public String getR20_LENDING() {
			return R20_LENDING;
		}

		public void setR20_LENDING(String r20_LENDING) {
			R20_LENDING = r20_LENDING;
		}

		public String getR20_NOMINAL_INTEREST_RATE() {
			return R20_NOMINAL_INTEREST_RATE;
		}

		public void setR20_NOMINAL_INTEREST_RATE(String r20_NOMINAL_INTEREST_RATE) {
			R20_NOMINAL_INTEREST_RATE = r20_NOMINAL_INTEREST_RATE;
		}

		public String getR20_AVG_EFFECTIVE_RATE() {
			return R20_AVG_EFFECTIVE_RATE;
		}

		public void setR20_AVG_EFFECTIVE_RATE(String r20_AVG_EFFECTIVE_RATE) {
			R20_AVG_EFFECTIVE_RATE = r20_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR20_VOLUME() {
			return R20_VOLUME;
		}

		public void setR20_VOLUME(BigDecimal r20_VOLUME) {
			R20_VOLUME = r20_VOLUME;
		}

		public String getR21_LENDING() {
			return R21_LENDING;
		}

		public void setR21_LENDING(String r21_LENDING) {
			R21_LENDING = r21_LENDING;
		}

		public String getR21_NOMINAL_INTEREST_RATE() {
			return R21_NOMINAL_INTEREST_RATE;
		}

		public void setR21_NOMINAL_INTEREST_RATE(String r21_NOMINAL_INTEREST_RATE) {
			R21_NOMINAL_INTEREST_RATE = r21_NOMINAL_INTEREST_RATE;
		}

		public String getR21_AVG_EFFECTIVE_RATE() {
			return R21_AVG_EFFECTIVE_RATE;
		}

		public void setR21_AVG_EFFECTIVE_RATE(String r21_AVG_EFFECTIVE_RATE) {
			R21_AVG_EFFECTIVE_RATE = r21_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR21_VOLUME() {
			return R21_VOLUME;
		}

		public void setR21_VOLUME(BigDecimal r21_VOLUME) {
			R21_VOLUME = r21_VOLUME;
		}

		public String getR22_LENDING() {
			return R22_LENDING;
		}

		public void setR22_LENDING(String r22_LENDING) {
			R22_LENDING = r22_LENDING;
		}

		public String getR22_NOMINAL_INTEREST_RATE() {
			return R22_NOMINAL_INTEREST_RATE;
		}

		public void setR22_NOMINAL_INTEREST_RATE(String r22_NOMINAL_INTEREST_RATE) {
			R22_NOMINAL_INTEREST_RATE = r22_NOMINAL_INTEREST_RATE;
		}

		public String getR22_AVG_EFFECTIVE_RATE() {
			return R22_AVG_EFFECTIVE_RATE;
		}

		public void setR22_AVG_EFFECTIVE_RATE(String r22_AVG_EFFECTIVE_RATE) {
			R22_AVG_EFFECTIVE_RATE = r22_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR22_VOLUME() {
			return R22_VOLUME;
		}

		public void setR22_VOLUME(BigDecimal r22_VOLUME) {
			R22_VOLUME = r22_VOLUME;
		}

		public String getR23_LENDING() {
			return R23_LENDING;
		}

		public void setR23_LENDING(String r23_LENDING) {
			R23_LENDING = r23_LENDING;
		}

		public String getR23_NOMINAL_INTEREST_RATE() {
			return R23_NOMINAL_INTEREST_RATE;
		}

		public void setR23_NOMINAL_INTEREST_RATE(String r23_NOMINAL_INTEREST_RATE) {
			R23_NOMINAL_INTEREST_RATE = r23_NOMINAL_INTEREST_RATE;
		}

		public String getR23_AVG_EFFECTIVE_RATE() {
			return R23_AVG_EFFECTIVE_RATE;
		}

		public void setR23_AVG_EFFECTIVE_RATE(String r23_AVG_EFFECTIVE_RATE) {
			R23_AVG_EFFECTIVE_RATE = r23_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR23_VOLUME() {
			return R23_VOLUME;
		}

		public void setR23_VOLUME(BigDecimal r23_VOLUME) {
			R23_VOLUME = r23_VOLUME;
		}

		public String getR24_LENDING() {
			return R24_LENDING;
		}

		public void setR24_LENDING(String r24_LENDING) {
			R24_LENDING = r24_LENDING;
		}

		public String getR24_NOMINAL_INTEREST_RATE() {
			return R24_NOMINAL_INTEREST_RATE;
		}

		public void setR24_NOMINAL_INTEREST_RATE(String r24_NOMINAL_INTEREST_RATE) {
			R24_NOMINAL_INTEREST_RATE = r24_NOMINAL_INTEREST_RATE;
		}

		public String getR24_AVG_EFFECTIVE_RATE() {
			return R24_AVG_EFFECTIVE_RATE;
		}

		public void setR24_AVG_EFFECTIVE_RATE(String r24_AVG_EFFECTIVE_RATE) {
			R24_AVG_EFFECTIVE_RATE = r24_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR24_VOLUME() {
			return R24_VOLUME;
		}

		public void setR24_VOLUME(BigDecimal r24_VOLUME) {
			R24_VOLUME = r24_VOLUME;
		}

		public String getR25_LENDING() {
			return R25_LENDING;
		}

		public void setR25_LENDING(String r25_LENDING) {
			R25_LENDING = r25_LENDING;
		}

		public String getR25_NOMINAL_INTEREST_RATE() {
			return R25_NOMINAL_INTEREST_RATE;
		}

		public void setR25_NOMINAL_INTEREST_RATE(String r25_NOMINAL_INTEREST_RATE) {
			R25_NOMINAL_INTEREST_RATE = r25_NOMINAL_INTEREST_RATE;
		}

		public String getR25_AVG_EFFECTIVE_RATE() {
			return R25_AVG_EFFECTIVE_RATE;
		}

		public void setR25_AVG_EFFECTIVE_RATE(String r25_AVG_EFFECTIVE_RATE) {
			R25_AVG_EFFECTIVE_RATE = r25_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR25_VOLUME() {
			return R25_VOLUME;
		}

		public void setR25_VOLUME(BigDecimal r25_VOLUME) {
			R25_VOLUME = r25_VOLUME;
		}

		public String getR26_LENDING() {
			return R26_LENDING;
		}

		public void setR26_LENDING(String r26_LENDING) {
			R26_LENDING = r26_LENDING;
		}

		public String getR26_NOMINAL_INTEREST_RATE() {
			return R26_NOMINAL_INTEREST_RATE;
		}

		public void setR26_NOMINAL_INTEREST_RATE(String r26_NOMINAL_INTEREST_RATE) {
			R26_NOMINAL_INTEREST_RATE = r26_NOMINAL_INTEREST_RATE;
		}

		public String getR26_AVG_EFFECTIVE_RATE() {
			return R26_AVG_EFFECTIVE_RATE;
		}

		public void setR26_AVG_EFFECTIVE_RATE(String r26_AVG_EFFECTIVE_RATE) {
			R26_AVG_EFFECTIVE_RATE = r26_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR26_VOLUME() {
			return R26_VOLUME;
		}

		public void setR26_VOLUME(BigDecimal r26_VOLUME) {
			R26_VOLUME = r26_VOLUME;
		}

		public String getR27_LENDING() {
			return R27_LENDING;
		}

		public void setR27_LENDING(String r27_LENDING) {
			R27_LENDING = r27_LENDING;
		}

		public String getR27_NOMINAL_INTEREST_RATE() {
			return R27_NOMINAL_INTEREST_RATE;
		}

		public void setR27_NOMINAL_INTEREST_RATE(String r27_NOMINAL_INTEREST_RATE) {
			R27_NOMINAL_INTEREST_RATE = r27_NOMINAL_INTEREST_RATE;
		}

		public String getR27_AVG_EFFECTIVE_RATE() {
			return R27_AVG_EFFECTIVE_RATE;
		}

		public void setR27_AVG_EFFECTIVE_RATE(String r27_AVG_EFFECTIVE_RATE) {
			R27_AVG_EFFECTIVE_RATE = r27_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR27_VOLUME() {
			return R27_VOLUME;
		}

		public void setR27_VOLUME(BigDecimal r27_VOLUME) {
			R27_VOLUME = r27_VOLUME;
		}

		public String getR28_LENDING() {
			return R28_LENDING;
		}

		public void setR28_LENDING(String r28_LENDING) {
			R28_LENDING = r28_LENDING;
		}

		public String getR28_NOMINAL_INTEREST_RATE() {
			return R28_NOMINAL_INTEREST_RATE;
		}

		public void setR28_NOMINAL_INTEREST_RATE(String r28_NOMINAL_INTEREST_RATE) {
			R28_NOMINAL_INTEREST_RATE = r28_NOMINAL_INTEREST_RATE;
		}

		public String getR28_AVG_EFFECTIVE_RATE() {
			return R28_AVG_EFFECTIVE_RATE;
		}

		public void setR28_AVG_EFFECTIVE_RATE(String r28_AVG_EFFECTIVE_RATE) {
			R28_AVG_EFFECTIVE_RATE = r28_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR28_VOLUME() {
			return R28_VOLUME;
		}

		public void setR28_VOLUME(BigDecimal r28_VOLUME) {
			R28_VOLUME = r28_VOLUME;
		}

		public String getR29_LENDING() {
			return R29_LENDING;
		}

		public void setR29_LENDING(String r29_LENDING) {
			R29_LENDING = r29_LENDING;
		}

		public String getR29_NOMINAL_INTEREST_RATE() {
			return R29_NOMINAL_INTEREST_RATE;
		}

		public void setR29_NOMINAL_INTEREST_RATE(String r29_NOMINAL_INTEREST_RATE) {
			R29_NOMINAL_INTEREST_RATE = r29_NOMINAL_INTEREST_RATE;
		}

		public String getR29_AVG_EFFECTIVE_RATE() {
			return R29_AVG_EFFECTIVE_RATE;
		}

		public void setR29_AVG_EFFECTIVE_RATE(String r29_AVG_EFFECTIVE_RATE) {
			R29_AVG_EFFECTIVE_RATE = r29_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR29_VOLUME() {
			return R29_VOLUME;
		}

		public void setR29_VOLUME(BigDecimal r29_VOLUME) {
			R29_VOLUME = r29_VOLUME;
		}

		public String getR30_LENDING() {
			return R30_LENDING;
		}

		public void setR30_LENDING(String r30_LENDING) {
			R30_LENDING = r30_LENDING;
		}

		public String getR30_NOMINAL_INTEREST_RATE() {
			return R30_NOMINAL_INTEREST_RATE;
		}

		public void setR30_NOMINAL_INTEREST_RATE(String r30_NOMINAL_INTEREST_RATE) {
			R30_NOMINAL_INTEREST_RATE = r30_NOMINAL_INTEREST_RATE;
		}

		public String getR30_AVG_EFFECTIVE_RATE() {
			return R30_AVG_EFFECTIVE_RATE;
		}

		public void setR30_AVG_EFFECTIVE_RATE(String r30_AVG_EFFECTIVE_RATE) {
			R30_AVG_EFFECTIVE_RATE = r30_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR30_VOLUME() {
			return R30_VOLUME;
		}

		public void setR30_VOLUME(BigDecimal r30_VOLUME) {
			R30_VOLUME = r30_VOLUME;
		}

		public String getR31_LENDING() {
			return R31_LENDING;
		}

		public void setR31_LENDING(String r31_LENDING) {
			R31_LENDING = r31_LENDING;
		}

		public String getR31_NOMINAL_INTEREST_RATE() {
			return R31_NOMINAL_INTEREST_RATE;
		}

		public void setR31_NOMINAL_INTEREST_RATE(String r31_NOMINAL_INTEREST_RATE) {
			R31_NOMINAL_INTEREST_RATE = r31_NOMINAL_INTEREST_RATE;
		}

		public String getR31_AVG_EFFECTIVE_RATE() {
			return R31_AVG_EFFECTIVE_RATE;
		}

		public void setR31_AVG_EFFECTIVE_RATE(String r31_AVG_EFFECTIVE_RATE) {
			R31_AVG_EFFECTIVE_RATE = r31_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR31_VOLUME() {
			return R31_VOLUME;
		}

		public void setR31_VOLUME(BigDecimal r31_VOLUME) {
			R31_VOLUME = r31_VOLUME;
		}

		public String getR32_LENDING() {
			return R32_LENDING;
		}

		public void setR32_LENDING(String r32_LENDING) {
			R32_LENDING = r32_LENDING;
		}

		public String getR32_NOMINAL_INTEREST_RATE() {
			return R32_NOMINAL_INTEREST_RATE;
		}

		public void setR32_NOMINAL_INTEREST_RATE(String r32_NOMINAL_INTEREST_RATE) {
			R32_NOMINAL_INTEREST_RATE = r32_NOMINAL_INTEREST_RATE;
		}

		public String getR32_AVG_EFFECTIVE_RATE() {
			return R32_AVG_EFFECTIVE_RATE;
		}

		public void setR32_AVG_EFFECTIVE_RATE(String r32_AVG_EFFECTIVE_RATE) {
			R32_AVG_EFFECTIVE_RATE = r32_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR32_VOLUME() {
			return R32_VOLUME;
		}

		public void setR32_VOLUME(BigDecimal r32_VOLUME) {
			R32_VOLUME = r32_VOLUME;
		}

		public String getR33_LENDING() {
			return R33_LENDING;
		}

		public void setR33_LENDING(String r33_LENDING) {
			R33_LENDING = r33_LENDING;
		}

		public String getR33_NOMINAL_INTEREST_RATE() {
			return R33_NOMINAL_INTEREST_RATE;
		}

		public void setR33_NOMINAL_INTEREST_RATE(String r33_NOMINAL_INTEREST_RATE) {
			R33_NOMINAL_INTEREST_RATE = r33_NOMINAL_INTEREST_RATE;
		}

		public String getR33_AVG_EFFECTIVE_RATE() {
			return R33_AVG_EFFECTIVE_RATE;
		}

		public void setR33_AVG_EFFECTIVE_RATE(String r33_AVG_EFFECTIVE_RATE) {
			R33_AVG_EFFECTIVE_RATE = r33_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR33_VOLUME() {
			return R33_VOLUME;
		}

		public void setR33_VOLUME(BigDecimal r33_VOLUME) {
			R33_VOLUME = r33_VOLUME;
		}

		public String getR34_LENDING() {
			return R34_LENDING;
		}

		public void setR34_LENDING(String r34_LENDING) {
			R34_LENDING = r34_LENDING;
		}

		public String getR34_NOMINAL_INTEREST_RATE() {
			return R34_NOMINAL_INTEREST_RATE;
		}

		public void setR34_NOMINAL_INTEREST_RATE(String r34_NOMINAL_INTEREST_RATE) {
			R34_NOMINAL_INTEREST_RATE = r34_NOMINAL_INTEREST_RATE;
		}

		public String getR34_AVG_EFFECTIVE_RATE() {
			return R34_AVG_EFFECTIVE_RATE;
		}

		public void setR34_AVG_EFFECTIVE_RATE(String r34_AVG_EFFECTIVE_RATE) {
			R34_AVG_EFFECTIVE_RATE = r34_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR34_VOLUME() {
			return R34_VOLUME;
		}

		public void setR34_VOLUME(BigDecimal r34_VOLUME) {
			R34_VOLUME = r34_VOLUME;
		}

		public String getR35_LENDING() {
			return R35_LENDING;
		}

		public void setR35_LENDING(String r35_LENDING) {
			R35_LENDING = r35_LENDING;
		}

		public String getR35_NOMINAL_INTEREST_RATE() {
			return R35_NOMINAL_INTEREST_RATE;
		}

		public void setR35_NOMINAL_INTEREST_RATE(String r35_NOMINAL_INTEREST_RATE) {
			R35_NOMINAL_INTEREST_RATE = r35_NOMINAL_INTEREST_RATE;
		}

		public String getR35_AVG_EFFECTIVE_RATE() {
			return R35_AVG_EFFECTIVE_RATE;
		}

		public void setR35_AVG_EFFECTIVE_RATE(String r35_AVG_EFFECTIVE_RATE) {
			R35_AVG_EFFECTIVE_RATE = r35_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR35_VOLUME() {
			return R35_VOLUME;
		}

		public void setR35_VOLUME(BigDecimal r35_VOLUME) {
			R35_VOLUME = r35_VOLUME;
		}

		public String getR36_LENDING() {
			return R36_LENDING;
		}

		public void setR36_LENDING(String r36_LENDING) {
			R36_LENDING = r36_LENDING;
		}

		public String getR36_NOMINAL_INTEREST_RATE() {
			return R36_NOMINAL_INTEREST_RATE;
		}

		public void setR36_NOMINAL_INTEREST_RATE(String r36_NOMINAL_INTEREST_RATE) {
			R36_NOMINAL_INTEREST_RATE = r36_NOMINAL_INTEREST_RATE;
		}

		public String getR36_AVG_EFFECTIVE_RATE() {
			return R36_AVG_EFFECTIVE_RATE;
		}

		public void setR36_AVG_EFFECTIVE_RATE(String r36_AVG_EFFECTIVE_RATE) {
			R36_AVG_EFFECTIVE_RATE = r36_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR36_VOLUME() {
			return R36_VOLUME;
		}

		public void setR36_VOLUME(BigDecimal r36_VOLUME) {
			R36_VOLUME = r36_VOLUME;
		}

		public String getR37_LENDING() {
			return R37_LENDING;
		}

		public void setR37_LENDING(String r37_LENDING) {
			R37_LENDING = r37_LENDING;
		}

		public String getR37_NOMINAL_INTEREST_RATE() {
			return R37_NOMINAL_INTEREST_RATE;
		}

		public void setR37_NOMINAL_INTEREST_RATE(String r37_NOMINAL_INTEREST_RATE) {
			R37_NOMINAL_INTEREST_RATE = r37_NOMINAL_INTEREST_RATE;
		}

		public String getR37_AVG_EFFECTIVE_RATE() {
			return R37_AVG_EFFECTIVE_RATE;
		}

		public void setR37_AVG_EFFECTIVE_RATE(String r37_AVG_EFFECTIVE_RATE) {
			R37_AVG_EFFECTIVE_RATE = r37_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR37_VOLUME() {
			return R37_VOLUME;
		}

		public void setR37_VOLUME(BigDecimal r37_VOLUME) {
			R37_VOLUME = r37_VOLUME;
		}

		public String getR38_LENDING() {
			return R38_LENDING;
		}

		public void setR38_LENDING(String r38_LENDING) {
			R38_LENDING = r38_LENDING;
		}

		public String getR38_NOMINAL_INTEREST_RATE() {
			return R38_NOMINAL_INTEREST_RATE;
		}

		public void setR38_NOMINAL_INTEREST_RATE(String r38_NOMINAL_INTEREST_RATE) {
			R38_NOMINAL_INTEREST_RATE = r38_NOMINAL_INTEREST_RATE;
		}

		public String getR38_AVG_EFFECTIVE_RATE() {
			return R38_AVG_EFFECTIVE_RATE;
		}

		public void setR38_AVG_EFFECTIVE_RATE(String r38_AVG_EFFECTIVE_RATE) {
			R38_AVG_EFFECTIVE_RATE = r38_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR38_VOLUME() {
			return R38_VOLUME;
		}

		public void setR38_VOLUME(BigDecimal r38_VOLUME) {
			R38_VOLUME = r38_VOLUME;
		}

		public String getR39_LENDING() {
			return R39_LENDING;
		}

		public void setR39_LENDING(String r39_LENDING) {
			R39_LENDING = r39_LENDING;
		}

		public String getR39_NOMINAL_INTEREST_RATE() {
			return R39_NOMINAL_INTEREST_RATE;
		}

		public void setR39_NOMINAL_INTEREST_RATE(String r39_NOMINAL_INTEREST_RATE) {
			R39_NOMINAL_INTEREST_RATE = r39_NOMINAL_INTEREST_RATE;
		}

		public String getR39_AVG_EFFECTIVE_RATE() {
			return R39_AVG_EFFECTIVE_RATE;
		}

		public void setR39_AVG_EFFECTIVE_RATE(String r39_AVG_EFFECTIVE_RATE) {
			R39_AVG_EFFECTIVE_RATE = r39_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR39_VOLUME() {
			return R39_VOLUME;
		}

		public void setR39_VOLUME(BigDecimal r39_VOLUME) {
			R39_VOLUME = r39_VOLUME;
		}

		public String getR40_LENDING() {
			return R40_LENDING;
		}

		public void setR40_LENDING(String r40_LENDING) {
			R40_LENDING = r40_LENDING;
		}

		public String getR40_NOMINAL_INTEREST_RATE() {
			return R40_NOMINAL_INTEREST_RATE;
		}

		public void setR40_NOMINAL_INTEREST_RATE(String r40_NOMINAL_INTEREST_RATE) {
			R40_NOMINAL_INTEREST_RATE = r40_NOMINAL_INTEREST_RATE;
		}

		public String getR40_AVG_EFFECTIVE_RATE() {
			return R40_AVG_EFFECTIVE_RATE;
		}

		public void setR40_AVG_EFFECTIVE_RATE(String r40_AVG_EFFECTIVE_RATE) {
			R40_AVG_EFFECTIVE_RATE = r40_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR40_VOLUME() {
			return R40_VOLUME;
		}

		public void setR40_VOLUME(BigDecimal r40_VOLUME) {
			R40_VOLUME = r40_VOLUME;
		}

		public String getR41_LENDING() {
			return R41_LENDING;
		}

		public void setR41_LENDING(String r41_LENDING) {
			R41_LENDING = r41_LENDING;
		}

		public String getR41_NOMINAL_INTEREST_RATE() {
			return R41_NOMINAL_INTEREST_RATE;
		}

		public void setR41_NOMINAL_INTEREST_RATE(String r41_NOMINAL_INTEREST_RATE) {
			R41_NOMINAL_INTEREST_RATE = r41_NOMINAL_INTEREST_RATE;
		}

		public String getR41_AVG_EFFECTIVE_RATE() {
			return R41_AVG_EFFECTIVE_RATE;
		}

		public void setR41_AVG_EFFECTIVE_RATE(String r41_AVG_EFFECTIVE_RATE) {
			R41_AVG_EFFECTIVE_RATE = r41_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR41_VOLUME() {
			return R41_VOLUME;
		}

		public void setR41_VOLUME(BigDecimal r41_VOLUME) {
			R41_VOLUME = r41_VOLUME;
		}

		public String getR42_LENDING() {
			return R42_LENDING;
		}

		public void setR42_LENDING(String r42_LENDING) {
			R42_LENDING = r42_LENDING;
		}

		public String getR42_NOMINAL_INTEREST_RATE() {
			return R42_NOMINAL_INTEREST_RATE;
		}

		public void setR42_NOMINAL_INTEREST_RATE(String r42_NOMINAL_INTEREST_RATE) {
			R42_NOMINAL_INTEREST_RATE = r42_NOMINAL_INTEREST_RATE;
		}

		public String getR42_AVG_EFFECTIVE_RATE() {
			return R42_AVG_EFFECTIVE_RATE;
		}

		public void setR42_AVG_EFFECTIVE_RATE(String r42_AVG_EFFECTIVE_RATE) {
			R42_AVG_EFFECTIVE_RATE = r42_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR42_VOLUME() {
			return R42_VOLUME;
		}

		public void setR42_VOLUME(BigDecimal r42_VOLUME) {
			R42_VOLUME = r42_VOLUME;
		}

		public Date getReport_date() {
			return report_date;
		}

		public void setReport_date(Date report_date) {
			this.report_date = report_date;
		}

		public BigDecimal getReport_version() {
			return report_version;
		}

		public void setReport_version(BigDecimal report_version) {
			this.report_version = report_version;
		}

		public Date getReportResubDate() {
			return reportResubDate;
		}

		public void setReportResubDate(Date reportResubDate) {
			this.reportResubDate = reportResubDate;
		}

		public String getReport_frequency() {
			return report_frequency;
		}

		public void setReport_frequency(String report_frequency) {
			this.report_frequency = report_frequency;
		}

		public String getReport_code() {
			return report_code;
		}

		public void setReport_code(String report_code) {
			this.report_code = report_code;
		}

		public String getReport_desc() {
			return report_desc;
		}

		public void setReport_desc(String report_desc) {
			this.report_desc = report_desc;
		}

		public String getEntity_flg() {
			return entity_flg;
		}

		public void setEntity_flg(String entity_flg) {
			this.entity_flg = entity_flg;
		}

		public String getModify_flg() {
			return modify_flg;
		}

		public void setModify_flg(String modify_flg) {
			this.modify_flg = modify_flg;
		}

		public String getDel_flg() {
			return del_flg;
		}

		public void setDel_flg(String del_flg) {
			this.del_flg = del_flg;
		}
	}

	// =========================================================
	// Inner entity: M_INT_RATES_RESUB_Detail_Entity
	// =========================================================
	public static class M_INT_RATES_RESUB_Detail_Entity {
		private String R11_LENDING;
		private String R11_NOMINAL_INTEREST_RATE;
		private String R11_AVG_EFFECTIVE_RATE;
		private BigDecimal R11_VOLUME;
		private String R12_LENDING;
		private String R12_NOMINAL_INTEREST_RATE;
		private String R12_AVG_EFFECTIVE_RATE;
		private BigDecimal R12_VOLUME;
		private String R13_LENDING;
		private String R13_NOMINAL_INTEREST_RATE;
		private String R13_AVG_EFFECTIVE_RATE;
		private BigDecimal R13_VOLUME;
		private String R14_LENDING;
		private String R14_NOMINAL_INTEREST_RATE;
		private String R14_AVG_EFFECTIVE_RATE;
		private BigDecimal R14_VOLUME;
		private String R15_LENDING;
		private String R15_NOMINAL_INTEREST_RATE;
		private String R15_AVG_EFFECTIVE_RATE;
		private BigDecimal R15_VOLUME;
		private String R16_LENDING;
		private String R16_NOMINAL_INTEREST_RATE;
		private String R16_AVG_EFFECTIVE_RATE;
		private BigDecimal R16_VOLUME;
		private String R17_LENDING;
		private String R17_NOMINAL_INTEREST_RATE;
		private String R17_AVG_EFFECTIVE_RATE;
		private BigDecimal R17_VOLUME;
		private String R18_LENDING;
		private String R18_NOMINAL_INTEREST_RATE;
		private String R18_AVG_EFFECTIVE_RATE;
		private BigDecimal R18_VOLUME;
		private String R19_LENDING;
		private String R19_NOMINAL_INTEREST_RATE;
		private String R19_AVG_EFFECTIVE_RATE;
		private BigDecimal R19_VOLUME;
		private String R20_LENDING;
		private String R20_NOMINAL_INTEREST_RATE;
		private String R20_AVG_EFFECTIVE_RATE;
		private BigDecimal R20_VOLUME;
		private String R21_LENDING;
		private String R21_NOMINAL_INTEREST_RATE;
		private String R21_AVG_EFFECTIVE_RATE;
		private BigDecimal R21_VOLUME;
		private String R22_LENDING;
		private String R22_NOMINAL_INTEREST_RATE;
		private String R22_AVG_EFFECTIVE_RATE;
		private BigDecimal R22_VOLUME;
		private String R23_LENDING;
		private String R23_NOMINAL_INTEREST_RATE;
		private String R23_AVG_EFFECTIVE_RATE;
		private BigDecimal R23_VOLUME;
		private String R24_LENDING;
		private String R24_NOMINAL_INTEREST_RATE;
		private String R24_AVG_EFFECTIVE_RATE;
		private BigDecimal R24_VOLUME;
		private String R25_LENDING;
		private String R25_NOMINAL_INTEREST_RATE;
		private String R25_AVG_EFFECTIVE_RATE;
		private BigDecimal R25_VOLUME;
		private String R26_LENDING;
		private String R26_NOMINAL_INTEREST_RATE;
		private String R26_AVG_EFFECTIVE_RATE;
		private BigDecimal R26_VOLUME;
		private String R27_LENDING;
		private String R27_NOMINAL_INTEREST_RATE;
		private String R27_AVG_EFFECTIVE_RATE;
		private BigDecimal R27_VOLUME;
		private String R28_LENDING;
		private String R28_NOMINAL_INTEREST_RATE;
		private String R28_AVG_EFFECTIVE_RATE;
		private BigDecimal R28_VOLUME;
		private String R29_LENDING;
		private String R29_NOMINAL_INTEREST_RATE;
		private String R29_AVG_EFFECTIVE_RATE;
		private BigDecimal R29_VOLUME;
		private String R30_LENDING;
		private String R30_NOMINAL_INTEREST_RATE;
		private String R30_AVG_EFFECTIVE_RATE;
		private BigDecimal R30_VOLUME;
		private String R31_LENDING;
		private String R31_NOMINAL_INTEREST_RATE;
		private String R31_AVG_EFFECTIVE_RATE;
		private BigDecimal R31_VOLUME;
		private String R32_LENDING;
		private String R32_NOMINAL_INTEREST_RATE;
		private String R32_AVG_EFFECTIVE_RATE;
		private BigDecimal R32_VOLUME;
		private String R33_LENDING;
		private String R33_NOMINAL_INTEREST_RATE;
		private String R33_AVG_EFFECTIVE_RATE;
		private BigDecimal R33_VOLUME;
		private String R34_LENDING;
		private String R34_NOMINAL_INTEREST_RATE;
		private String R34_AVG_EFFECTIVE_RATE;
		private BigDecimal R34_VOLUME;
		private String R35_LENDING;
		private String R35_NOMINAL_INTEREST_RATE;
		private String R35_AVG_EFFECTIVE_RATE;
		private BigDecimal R35_VOLUME;
		private String R36_LENDING;
		private String R36_NOMINAL_INTEREST_RATE;
		private String R36_AVG_EFFECTIVE_RATE;
		private BigDecimal R36_VOLUME;
		private String R37_LENDING;
		private String R37_NOMINAL_INTEREST_RATE;
		private String R37_AVG_EFFECTIVE_RATE;
		private BigDecimal R37_VOLUME;
		private String R38_LENDING;
		private String R38_NOMINAL_INTEREST_RATE;
		private String R38_AVG_EFFECTIVE_RATE;
		private BigDecimal R38_VOLUME;
		private String R39_LENDING;
		private String R39_NOMINAL_INTEREST_RATE;
		private String R39_AVG_EFFECTIVE_RATE;
		private BigDecimal R39_VOLUME;
		private String R40_LENDING;
		private String R40_NOMINAL_INTEREST_RATE;
		private String R40_AVG_EFFECTIVE_RATE;
		private BigDecimal R40_VOLUME;
		private String R41_LENDING;
		private String R41_NOMINAL_INTEREST_RATE;
		private String R41_AVG_EFFECTIVE_RATE;
		private BigDecimal R41_VOLUME;
		private String R42_LENDING;
		private String R42_NOMINAL_INTEREST_RATE;
		private String R42_AVG_EFFECTIVE_RATE;
		private BigDecimal R42_VOLUME;

		private Date report_date;
		private BigDecimal report_version;
		private Date reportResubDate;
		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		public String getR11_LENDING() {
			return R11_LENDING;
		}

		public void setR11_LENDING(String r11_LENDING) {
			R11_LENDING = r11_LENDING;
		}

		public String getR11_NOMINAL_INTEREST_RATE() {
			return R11_NOMINAL_INTEREST_RATE;
		}

		public void setR11_NOMINAL_INTEREST_RATE(String r11_NOMINAL_INTEREST_RATE) {
			R11_NOMINAL_INTEREST_RATE = r11_NOMINAL_INTEREST_RATE;
		}

		public String getR11_AVG_EFFECTIVE_RATE() {
			return R11_AVG_EFFECTIVE_RATE;
		}

		public void setR11_AVG_EFFECTIVE_RATE(String r11_AVG_EFFECTIVE_RATE) {
			R11_AVG_EFFECTIVE_RATE = r11_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR11_VOLUME() {
			return R11_VOLUME;
		}

		public void setR11_VOLUME(BigDecimal r11_VOLUME) {
			R11_VOLUME = r11_VOLUME;
		}

		public String getR12_LENDING() {
			return R12_LENDING;
		}

		public void setR12_LENDING(String r12_LENDING) {
			R12_LENDING = r12_LENDING;
		}

		public String getR12_NOMINAL_INTEREST_RATE() {
			return R12_NOMINAL_INTEREST_RATE;
		}

		public void setR12_NOMINAL_INTEREST_RATE(String r12_NOMINAL_INTEREST_RATE) {
			R12_NOMINAL_INTEREST_RATE = r12_NOMINAL_INTEREST_RATE;
		}

		public String getR12_AVG_EFFECTIVE_RATE() {
			return R12_AVG_EFFECTIVE_RATE;
		}

		public void setR12_AVG_EFFECTIVE_RATE(String r12_AVG_EFFECTIVE_RATE) {
			R12_AVG_EFFECTIVE_RATE = r12_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR12_VOLUME() {
			return R12_VOLUME;
		}

		public void setR12_VOLUME(BigDecimal r12_VOLUME) {
			R12_VOLUME = r12_VOLUME;
		}

		public String getR13_LENDING() {
			return R13_LENDING;
		}

		public void setR13_LENDING(String r13_LENDING) {
			R13_LENDING = r13_LENDING;
		}

		public String getR13_NOMINAL_INTEREST_RATE() {
			return R13_NOMINAL_INTEREST_RATE;
		}

		public void setR13_NOMINAL_INTEREST_RATE(String r13_NOMINAL_INTEREST_RATE) {
			R13_NOMINAL_INTEREST_RATE = r13_NOMINAL_INTEREST_RATE;
		}

		public String getR13_AVG_EFFECTIVE_RATE() {
			return R13_AVG_EFFECTIVE_RATE;
		}

		public void setR13_AVG_EFFECTIVE_RATE(String r13_AVG_EFFECTIVE_RATE) {
			R13_AVG_EFFECTIVE_RATE = r13_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR13_VOLUME() {
			return R13_VOLUME;
		}

		public void setR13_VOLUME(BigDecimal r13_VOLUME) {
			R13_VOLUME = r13_VOLUME;
		}

		public String getR14_LENDING() {
			return R14_LENDING;
		}

		public void setR14_LENDING(String r14_LENDING) {
			R14_LENDING = r14_LENDING;
		}

		public String getR14_NOMINAL_INTEREST_RATE() {
			return R14_NOMINAL_INTEREST_RATE;
		}

		public void setR14_NOMINAL_INTEREST_RATE(String r14_NOMINAL_INTEREST_RATE) {
			R14_NOMINAL_INTEREST_RATE = r14_NOMINAL_INTEREST_RATE;
		}

		public String getR14_AVG_EFFECTIVE_RATE() {
			return R14_AVG_EFFECTIVE_RATE;
		}

		public void setR14_AVG_EFFECTIVE_RATE(String r14_AVG_EFFECTIVE_RATE) {
			R14_AVG_EFFECTIVE_RATE = r14_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR14_VOLUME() {
			return R14_VOLUME;
		}

		public void setR14_VOLUME(BigDecimal r14_VOLUME) {
			R14_VOLUME = r14_VOLUME;
		}

		public String getR15_LENDING() {
			return R15_LENDING;
		}

		public void setR15_LENDING(String r15_LENDING) {
			R15_LENDING = r15_LENDING;
		}

		public String getR15_NOMINAL_INTEREST_RATE() {
			return R15_NOMINAL_INTEREST_RATE;
		}

		public void setR15_NOMINAL_INTEREST_RATE(String r15_NOMINAL_INTEREST_RATE) {
			R15_NOMINAL_INTEREST_RATE = r15_NOMINAL_INTEREST_RATE;
		}

		public String getR15_AVG_EFFECTIVE_RATE() {
			return R15_AVG_EFFECTIVE_RATE;
		}

		public void setR15_AVG_EFFECTIVE_RATE(String r15_AVG_EFFECTIVE_RATE) {
			R15_AVG_EFFECTIVE_RATE = r15_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR15_VOLUME() {
			return R15_VOLUME;
		}

		public void setR15_VOLUME(BigDecimal r15_VOLUME) {
			R15_VOLUME = r15_VOLUME;
		}

		public String getR16_LENDING() {
			return R16_LENDING;
		}

		public void setR16_LENDING(String r16_LENDING) {
			R16_LENDING = r16_LENDING;
		}

		public String getR16_NOMINAL_INTEREST_RATE() {
			return R16_NOMINAL_INTEREST_RATE;
		}

		public void setR16_NOMINAL_INTEREST_RATE(String r16_NOMINAL_INTEREST_RATE) {
			R16_NOMINAL_INTEREST_RATE = r16_NOMINAL_INTEREST_RATE;
		}

		public String getR16_AVG_EFFECTIVE_RATE() {
			return R16_AVG_EFFECTIVE_RATE;
		}

		public void setR16_AVG_EFFECTIVE_RATE(String r16_AVG_EFFECTIVE_RATE) {
			R16_AVG_EFFECTIVE_RATE = r16_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR16_VOLUME() {
			return R16_VOLUME;
		}

		public void setR16_VOLUME(BigDecimal r16_VOLUME) {
			R16_VOLUME = r16_VOLUME;
		}

		public String getR17_LENDING() {
			return R17_LENDING;
		}

		public void setR17_LENDING(String r17_LENDING) {
			R17_LENDING = r17_LENDING;
		}

		public String getR17_NOMINAL_INTEREST_RATE() {
			return R17_NOMINAL_INTEREST_RATE;
		}

		public void setR17_NOMINAL_INTEREST_RATE(String r17_NOMINAL_INTEREST_RATE) {
			R17_NOMINAL_INTEREST_RATE = r17_NOMINAL_INTEREST_RATE;
		}

		public String getR17_AVG_EFFECTIVE_RATE() {
			return R17_AVG_EFFECTIVE_RATE;
		}

		public void setR17_AVG_EFFECTIVE_RATE(String r17_AVG_EFFECTIVE_RATE) {
			R17_AVG_EFFECTIVE_RATE = r17_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR17_VOLUME() {
			return R17_VOLUME;
		}

		public void setR17_VOLUME(BigDecimal r17_VOLUME) {
			R17_VOLUME = r17_VOLUME;
		}

		public String getR18_LENDING() {
			return R18_LENDING;
		}

		public void setR18_LENDING(String r18_LENDING) {
			R18_LENDING = r18_LENDING;
		}

		public String getR18_NOMINAL_INTEREST_RATE() {
			return R18_NOMINAL_INTEREST_RATE;
		}

		public void setR18_NOMINAL_INTEREST_RATE(String r18_NOMINAL_INTEREST_RATE) {
			R18_NOMINAL_INTEREST_RATE = r18_NOMINAL_INTEREST_RATE;
		}

		public String getR18_AVG_EFFECTIVE_RATE() {
			return R18_AVG_EFFECTIVE_RATE;
		}

		public void setR18_AVG_EFFECTIVE_RATE(String r18_AVG_EFFECTIVE_RATE) {
			R18_AVG_EFFECTIVE_RATE = r18_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR18_VOLUME() {
			return R18_VOLUME;
		}

		public void setR18_VOLUME(BigDecimal r18_VOLUME) {
			R18_VOLUME = r18_VOLUME;
		}

		public String getR19_LENDING() {
			return R19_LENDING;
		}

		public void setR19_LENDING(String r19_LENDING) {
			R19_LENDING = r19_LENDING;
		}

		public String getR19_NOMINAL_INTEREST_RATE() {
			return R19_NOMINAL_INTEREST_RATE;
		}

		public void setR19_NOMINAL_INTEREST_RATE(String r19_NOMINAL_INTEREST_RATE) {
			R19_NOMINAL_INTEREST_RATE = r19_NOMINAL_INTEREST_RATE;
		}

		public String getR19_AVG_EFFECTIVE_RATE() {
			return R19_AVG_EFFECTIVE_RATE;
		}

		public void setR19_AVG_EFFECTIVE_RATE(String r19_AVG_EFFECTIVE_RATE) {
			R19_AVG_EFFECTIVE_RATE = r19_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR19_VOLUME() {
			return R19_VOLUME;
		}

		public void setR19_VOLUME(BigDecimal r19_VOLUME) {
			R19_VOLUME = r19_VOLUME;
		}

		public String getR20_LENDING() {
			return R20_LENDING;
		}

		public void setR20_LENDING(String r20_LENDING) {
			R20_LENDING = r20_LENDING;
		}

		public String getR20_NOMINAL_INTEREST_RATE() {
			return R20_NOMINAL_INTEREST_RATE;
		}

		public void setR20_NOMINAL_INTEREST_RATE(String r20_NOMINAL_INTEREST_RATE) {
			R20_NOMINAL_INTEREST_RATE = r20_NOMINAL_INTEREST_RATE;
		}

		public String getR20_AVG_EFFECTIVE_RATE() {
			return R20_AVG_EFFECTIVE_RATE;
		}

		public void setR20_AVG_EFFECTIVE_RATE(String r20_AVG_EFFECTIVE_RATE) {
			R20_AVG_EFFECTIVE_RATE = r20_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR20_VOLUME() {
			return R20_VOLUME;
		}

		public void setR20_VOLUME(BigDecimal r20_VOLUME) {
			R20_VOLUME = r20_VOLUME;
		}

		public String getR21_LENDING() {
			return R21_LENDING;
		}

		public void setR21_LENDING(String r21_LENDING) {
			R21_LENDING = r21_LENDING;
		}

		public String getR21_NOMINAL_INTEREST_RATE() {
			return R21_NOMINAL_INTEREST_RATE;
		}

		public void setR21_NOMINAL_INTEREST_RATE(String r21_NOMINAL_INTEREST_RATE) {
			R21_NOMINAL_INTEREST_RATE = r21_NOMINAL_INTEREST_RATE;
		}

		public String getR21_AVG_EFFECTIVE_RATE() {
			return R21_AVG_EFFECTIVE_RATE;
		}

		public void setR21_AVG_EFFECTIVE_RATE(String r21_AVG_EFFECTIVE_RATE) {
			R21_AVG_EFFECTIVE_RATE = r21_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR21_VOLUME() {
			return R21_VOLUME;
		}

		public void setR21_VOLUME(BigDecimal r21_VOLUME) {
			R21_VOLUME = r21_VOLUME;
		}

		public String getR22_LENDING() {
			return R22_LENDING;
		}

		public void setR22_LENDING(String r22_LENDING) {
			R22_LENDING = r22_LENDING;
		}

		public String getR22_NOMINAL_INTEREST_RATE() {
			return R22_NOMINAL_INTEREST_RATE;
		}

		public void setR22_NOMINAL_INTEREST_RATE(String r22_NOMINAL_INTEREST_RATE) {
			R22_NOMINAL_INTEREST_RATE = r22_NOMINAL_INTEREST_RATE;
		}

		public String getR22_AVG_EFFECTIVE_RATE() {
			return R22_AVG_EFFECTIVE_RATE;
		}

		public void setR22_AVG_EFFECTIVE_RATE(String r22_AVG_EFFECTIVE_RATE) {
			R22_AVG_EFFECTIVE_RATE = r22_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR22_VOLUME() {
			return R22_VOLUME;
		}

		public void setR22_VOLUME(BigDecimal r22_VOLUME) {
			R22_VOLUME = r22_VOLUME;
		}

		public String getR23_LENDING() {
			return R23_LENDING;
		}

		public void setR23_LENDING(String r23_LENDING) {
			R23_LENDING = r23_LENDING;
		}

		public String getR23_NOMINAL_INTEREST_RATE() {
			return R23_NOMINAL_INTEREST_RATE;
		}

		public void setR23_NOMINAL_INTEREST_RATE(String r23_NOMINAL_INTEREST_RATE) {
			R23_NOMINAL_INTEREST_RATE = r23_NOMINAL_INTEREST_RATE;
		}

		public String getR23_AVG_EFFECTIVE_RATE() {
			return R23_AVG_EFFECTIVE_RATE;
		}

		public void setR23_AVG_EFFECTIVE_RATE(String r23_AVG_EFFECTIVE_RATE) {
			R23_AVG_EFFECTIVE_RATE = r23_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR23_VOLUME() {
			return R23_VOLUME;
		}

		public void setR23_VOLUME(BigDecimal r23_VOLUME) {
			R23_VOLUME = r23_VOLUME;
		}

		public String getR24_LENDING() {
			return R24_LENDING;
		}

		public void setR24_LENDING(String r24_LENDING) {
			R24_LENDING = r24_LENDING;
		}

		public String getR24_NOMINAL_INTEREST_RATE() {
			return R24_NOMINAL_INTEREST_RATE;
		}

		public void setR24_NOMINAL_INTEREST_RATE(String r24_NOMINAL_INTEREST_RATE) {
			R24_NOMINAL_INTEREST_RATE = r24_NOMINAL_INTEREST_RATE;
		}

		public String getR24_AVG_EFFECTIVE_RATE() {
			return R24_AVG_EFFECTIVE_RATE;
		}

		public void setR24_AVG_EFFECTIVE_RATE(String r24_AVG_EFFECTIVE_RATE) {
			R24_AVG_EFFECTIVE_RATE = r24_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR24_VOLUME() {
			return R24_VOLUME;
		}

		public void setR24_VOLUME(BigDecimal r24_VOLUME) {
			R24_VOLUME = r24_VOLUME;
		}

		public String getR25_LENDING() {
			return R25_LENDING;
		}

		public void setR25_LENDING(String r25_LENDING) {
			R25_LENDING = r25_LENDING;
		}

		public String getR25_NOMINAL_INTEREST_RATE() {
			return R25_NOMINAL_INTEREST_RATE;
		}

		public void setR25_NOMINAL_INTEREST_RATE(String r25_NOMINAL_INTEREST_RATE) {
			R25_NOMINAL_INTEREST_RATE = r25_NOMINAL_INTEREST_RATE;
		}

		public String getR25_AVG_EFFECTIVE_RATE() {
			return R25_AVG_EFFECTIVE_RATE;
		}

		public void setR25_AVG_EFFECTIVE_RATE(String r25_AVG_EFFECTIVE_RATE) {
			R25_AVG_EFFECTIVE_RATE = r25_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR25_VOLUME() {
			return R25_VOLUME;
		}

		public void setR25_VOLUME(BigDecimal r25_VOLUME) {
			R25_VOLUME = r25_VOLUME;
		}

		public String getR26_LENDING() {
			return R26_LENDING;
		}

		public void setR26_LENDING(String r26_LENDING) {
			R26_LENDING = r26_LENDING;
		}

		public String getR26_NOMINAL_INTEREST_RATE() {
			return R26_NOMINAL_INTEREST_RATE;
		}

		public void setR26_NOMINAL_INTEREST_RATE(String r26_NOMINAL_INTEREST_RATE) {
			R26_NOMINAL_INTEREST_RATE = r26_NOMINAL_INTEREST_RATE;
		}

		public String getR26_AVG_EFFECTIVE_RATE() {
			return R26_AVG_EFFECTIVE_RATE;
		}

		public void setR26_AVG_EFFECTIVE_RATE(String r26_AVG_EFFECTIVE_RATE) {
			R26_AVG_EFFECTIVE_RATE = r26_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR26_VOLUME() {
			return R26_VOLUME;
		}

		public void setR26_VOLUME(BigDecimal r26_VOLUME) {
			R26_VOLUME = r26_VOLUME;
		}

		public String getR27_LENDING() {
			return R27_LENDING;
		}

		public void setR27_LENDING(String r27_LENDING) {
			R27_LENDING = r27_LENDING;
		}

		public String getR27_NOMINAL_INTEREST_RATE() {
			return R27_NOMINAL_INTEREST_RATE;
		}

		public void setR27_NOMINAL_INTEREST_RATE(String r27_NOMINAL_INTEREST_RATE) {
			R27_NOMINAL_INTEREST_RATE = r27_NOMINAL_INTEREST_RATE;
		}

		public String getR27_AVG_EFFECTIVE_RATE() {
			return R27_AVG_EFFECTIVE_RATE;
		}

		public void setR27_AVG_EFFECTIVE_RATE(String r27_AVG_EFFECTIVE_RATE) {
			R27_AVG_EFFECTIVE_RATE = r27_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR27_VOLUME() {
			return R27_VOLUME;
		}

		public void setR27_VOLUME(BigDecimal r27_VOLUME) {
			R27_VOLUME = r27_VOLUME;
		}

		public String getR28_LENDING() {
			return R28_LENDING;
		}

		public void setR28_LENDING(String r28_LENDING) {
			R28_LENDING = r28_LENDING;
		}

		public String getR28_NOMINAL_INTEREST_RATE() {
			return R28_NOMINAL_INTEREST_RATE;
		}

		public void setR28_NOMINAL_INTEREST_RATE(String r28_NOMINAL_INTEREST_RATE) {
			R28_NOMINAL_INTEREST_RATE = r28_NOMINAL_INTEREST_RATE;
		}

		public String getR28_AVG_EFFECTIVE_RATE() {
			return R28_AVG_EFFECTIVE_RATE;
		}

		public void setR28_AVG_EFFECTIVE_RATE(String r28_AVG_EFFECTIVE_RATE) {
			R28_AVG_EFFECTIVE_RATE = r28_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR28_VOLUME() {
			return R28_VOLUME;
		}

		public void setR28_VOLUME(BigDecimal r28_VOLUME) {
			R28_VOLUME = r28_VOLUME;
		}

		public String getR29_LENDING() {
			return R29_LENDING;
		}

		public void setR29_LENDING(String r29_LENDING) {
			R29_LENDING = r29_LENDING;
		}

		public String getR29_NOMINAL_INTEREST_RATE() {
			return R29_NOMINAL_INTEREST_RATE;
		}

		public void setR29_NOMINAL_INTEREST_RATE(String r29_NOMINAL_INTEREST_RATE) {
			R29_NOMINAL_INTEREST_RATE = r29_NOMINAL_INTEREST_RATE;
		}

		public String getR29_AVG_EFFECTIVE_RATE() {
			return R29_AVG_EFFECTIVE_RATE;
		}

		public void setR29_AVG_EFFECTIVE_RATE(String r29_AVG_EFFECTIVE_RATE) {
			R29_AVG_EFFECTIVE_RATE = r29_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR29_VOLUME() {
			return R29_VOLUME;
		}

		public void setR29_VOLUME(BigDecimal r29_VOLUME) {
			R29_VOLUME = r29_VOLUME;
		}

		public String getR30_LENDING() {
			return R30_LENDING;
		}

		public void setR30_LENDING(String r30_LENDING) {
			R30_LENDING = r30_LENDING;
		}

		public String getR30_NOMINAL_INTEREST_RATE() {
			return R30_NOMINAL_INTEREST_RATE;
		}

		public void setR30_NOMINAL_INTEREST_RATE(String r30_NOMINAL_INTEREST_RATE) {
			R30_NOMINAL_INTEREST_RATE = r30_NOMINAL_INTEREST_RATE;
		}

		public String getR30_AVG_EFFECTIVE_RATE() {
			return R30_AVG_EFFECTIVE_RATE;
		}

		public void setR30_AVG_EFFECTIVE_RATE(String r30_AVG_EFFECTIVE_RATE) {
			R30_AVG_EFFECTIVE_RATE = r30_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR30_VOLUME() {
			return R30_VOLUME;
		}

		public void setR30_VOLUME(BigDecimal r30_VOLUME) {
			R30_VOLUME = r30_VOLUME;
		}

		public String getR31_LENDING() {
			return R31_LENDING;
		}

		public void setR31_LENDING(String r31_LENDING) {
			R31_LENDING = r31_LENDING;
		}

		public String getR31_NOMINAL_INTEREST_RATE() {
			return R31_NOMINAL_INTEREST_RATE;
		}

		public void setR31_NOMINAL_INTEREST_RATE(String r31_NOMINAL_INTEREST_RATE) {
			R31_NOMINAL_INTEREST_RATE = r31_NOMINAL_INTEREST_RATE;
		}

		public String getR31_AVG_EFFECTIVE_RATE() {
			return R31_AVG_EFFECTIVE_RATE;
		}

		public void setR31_AVG_EFFECTIVE_RATE(String r31_AVG_EFFECTIVE_RATE) {
			R31_AVG_EFFECTIVE_RATE = r31_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR31_VOLUME() {
			return R31_VOLUME;
		}

		public void setR31_VOLUME(BigDecimal r31_VOLUME) {
			R31_VOLUME = r31_VOLUME;
		}

		public String getR32_LENDING() {
			return R32_LENDING;
		}

		public void setR32_LENDING(String r32_LENDING) {
			R32_LENDING = r32_LENDING;
		}

		public String getR32_NOMINAL_INTEREST_RATE() {
			return R32_NOMINAL_INTEREST_RATE;
		}

		public void setR32_NOMINAL_INTEREST_RATE(String r32_NOMINAL_INTEREST_RATE) {
			R32_NOMINAL_INTEREST_RATE = r32_NOMINAL_INTEREST_RATE;
		}

		public String getR32_AVG_EFFECTIVE_RATE() {
			return R32_AVG_EFFECTIVE_RATE;
		}

		public void setR32_AVG_EFFECTIVE_RATE(String r32_AVG_EFFECTIVE_RATE) {
			R32_AVG_EFFECTIVE_RATE = r32_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR32_VOLUME() {
			return R32_VOLUME;
		}

		public void setR32_VOLUME(BigDecimal r32_VOLUME) {
			R32_VOLUME = r32_VOLUME;
		}

		public String getR33_LENDING() {
			return R33_LENDING;
		}

		public void setR33_LENDING(String r33_LENDING) {
			R33_LENDING = r33_LENDING;
		}

		public String getR33_NOMINAL_INTEREST_RATE() {
			return R33_NOMINAL_INTEREST_RATE;
		}

		public void setR33_NOMINAL_INTEREST_RATE(String r33_NOMINAL_INTEREST_RATE) {
			R33_NOMINAL_INTEREST_RATE = r33_NOMINAL_INTEREST_RATE;
		}

		public String getR33_AVG_EFFECTIVE_RATE() {
			return R33_AVG_EFFECTIVE_RATE;
		}

		public void setR33_AVG_EFFECTIVE_RATE(String r33_AVG_EFFECTIVE_RATE) {
			R33_AVG_EFFECTIVE_RATE = r33_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR33_VOLUME() {
			return R33_VOLUME;
		}

		public void setR33_VOLUME(BigDecimal r33_VOLUME) {
			R33_VOLUME = r33_VOLUME;
		}

		public String getR34_LENDING() {
			return R34_LENDING;
		}

		public void setR34_LENDING(String r34_LENDING) {
			R34_LENDING = r34_LENDING;
		}

		public String getR34_NOMINAL_INTEREST_RATE() {
			return R34_NOMINAL_INTEREST_RATE;
		}

		public void setR34_NOMINAL_INTEREST_RATE(String r34_NOMINAL_INTEREST_RATE) {
			R34_NOMINAL_INTEREST_RATE = r34_NOMINAL_INTEREST_RATE;
		}

		public String getR34_AVG_EFFECTIVE_RATE() {
			return R34_AVG_EFFECTIVE_RATE;
		}

		public void setR34_AVG_EFFECTIVE_RATE(String r34_AVG_EFFECTIVE_RATE) {
			R34_AVG_EFFECTIVE_RATE = r34_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR34_VOLUME() {
			return R34_VOLUME;
		}

		public void setR34_VOLUME(BigDecimal r34_VOLUME) {
			R34_VOLUME = r34_VOLUME;
		}

		public String getR35_LENDING() {
			return R35_LENDING;
		}

		public void setR35_LENDING(String r35_LENDING) {
			R35_LENDING = r35_LENDING;
		}

		public String getR35_NOMINAL_INTEREST_RATE() {
			return R35_NOMINAL_INTEREST_RATE;
		}

		public void setR35_NOMINAL_INTEREST_RATE(String r35_NOMINAL_INTEREST_RATE) {
			R35_NOMINAL_INTEREST_RATE = r35_NOMINAL_INTEREST_RATE;
		}

		public String getR35_AVG_EFFECTIVE_RATE() {
			return R35_AVG_EFFECTIVE_RATE;
		}

		public void setR35_AVG_EFFECTIVE_RATE(String r35_AVG_EFFECTIVE_RATE) {
			R35_AVG_EFFECTIVE_RATE = r35_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR35_VOLUME() {
			return R35_VOLUME;
		}

		public void setR35_VOLUME(BigDecimal r35_VOLUME) {
			R35_VOLUME = r35_VOLUME;
		}

		public String getR36_LENDING() {
			return R36_LENDING;
		}

		public void setR36_LENDING(String r36_LENDING) {
			R36_LENDING = r36_LENDING;
		}

		public String getR36_NOMINAL_INTEREST_RATE() {
			return R36_NOMINAL_INTEREST_RATE;
		}

		public void setR36_NOMINAL_INTEREST_RATE(String r36_NOMINAL_INTEREST_RATE) {
			R36_NOMINAL_INTEREST_RATE = r36_NOMINAL_INTEREST_RATE;
		}

		public String getR36_AVG_EFFECTIVE_RATE() {
			return R36_AVG_EFFECTIVE_RATE;
		}

		public void setR36_AVG_EFFECTIVE_RATE(String r36_AVG_EFFECTIVE_RATE) {
			R36_AVG_EFFECTIVE_RATE = r36_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR36_VOLUME() {
			return R36_VOLUME;
		}

		public void setR36_VOLUME(BigDecimal r36_VOLUME) {
			R36_VOLUME = r36_VOLUME;
		}

		public String getR37_LENDING() {
			return R37_LENDING;
		}

		public void setR37_LENDING(String r37_LENDING) {
			R37_LENDING = r37_LENDING;
		}

		public String getR37_NOMINAL_INTEREST_RATE() {
			return R37_NOMINAL_INTEREST_RATE;
		}

		public void setR37_NOMINAL_INTEREST_RATE(String r37_NOMINAL_INTEREST_RATE) {
			R37_NOMINAL_INTEREST_RATE = r37_NOMINAL_INTEREST_RATE;
		}

		public String getR37_AVG_EFFECTIVE_RATE() {
			return R37_AVG_EFFECTIVE_RATE;
		}

		public void setR37_AVG_EFFECTIVE_RATE(String r37_AVG_EFFECTIVE_RATE) {
			R37_AVG_EFFECTIVE_RATE = r37_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR37_VOLUME() {
			return R37_VOLUME;
		}

		public void setR37_VOLUME(BigDecimal r37_VOLUME) {
			R37_VOLUME = r37_VOLUME;
		}

		public String getR38_LENDING() {
			return R38_LENDING;
		}

		public void setR38_LENDING(String r38_LENDING) {
			R38_LENDING = r38_LENDING;
		}

		public String getR38_NOMINAL_INTEREST_RATE() {
			return R38_NOMINAL_INTEREST_RATE;
		}

		public void setR38_NOMINAL_INTEREST_RATE(String r38_NOMINAL_INTEREST_RATE) {
			R38_NOMINAL_INTEREST_RATE = r38_NOMINAL_INTEREST_RATE;
		}

		public String getR38_AVG_EFFECTIVE_RATE() {
			return R38_AVG_EFFECTIVE_RATE;
		}

		public void setR38_AVG_EFFECTIVE_RATE(String r38_AVG_EFFECTIVE_RATE) {
			R38_AVG_EFFECTIVE_RATE = r38_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR38_VOLUME() {
			return R38_VOLUME;
		}

		public void setR38_VOLUME(BigDecimal r38_VOLUME) {
			R38_VOLUME = r38_VOLUME;
		}

		public String getR39_LENDING() {
			return R39_LENDING;
		}

		public void setR39_LENDING(String r39_LENDING) {
			R39_LENDING = r39_LENDING;
		}

		public String getR39_NOMINAL_INTEREST_RATE() {
			return R39_NOMINAL_INTEREST_RATE;
		}

		public void setR39_NOMINAL_INTEREST_RATE(String r39_NOMINAL_INTEREST_RATE) {
			R39_NOMINAL_INTEREST_RATE = r39_NOMINAL_INTEREST_RATE;
		}

		public String getR39_AVG_EFFECTIVE_RATE() {
			return R39_AVG_EFFECTIVE_RATE;
		}

		public void setR39_AVG_EFFECTIVE_RATE(String r39_AVG_EFFECTIVE_RATE) {
			R39_AVG_EFFECTIVE_RATE = r39_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR39_VOLUME() {
			return R39_VOLUME;
		}

		public void setR39_VOLUME(BigDecimal r39_VOLUME) {
			R39_VOLUME = r39_VOLUME;
		}

		public String getR40_LENDING() {
			return R40_LENDING;
		}

		public void setR40_LENDING(String r40_LENDING) {
			R40_LENDING = r40_LENDING;
		}

		public String getR40_NOMINAL_INTEREST_RATE() {
			return R40_NOMINAL_INTEREST_RATE;
		}

		public void setR40_NOMINAL_INTEREST_RATE(String r40_NOMINAL_INTEREST_RATE) {
			R40_NOMINAL_INTEREST_RATE = r40_NOMINAL_INTEREST_RATE;
		}

		public String getR40_AVG_EFFECTIVE_RATE() {
			return R40_AVG_EFFECTIVE_RATE;
		}

		public void setR40_AVG_EFFECTIVE_RATE(String r40_AVG_EFFECTIVE_RATE) {
			R40_AVG_EFFECTIVE_RATE = r40_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR40_VOLUME() {
			return R40_VOLUME;
		}

		public void setR40_VOLUME(BigDecimal r40_VOLUME) {
			R40_VOLUME = r40_VOLUME;
		}

		public String getR41_LENDING() {
			return R41_LENDING;
		}

		public void setR41_LENDING(String r41_LENDING) {
			R41_LENDING = r41_LENDING;
		}

		public String getR41_NOMINAL_INTEREST_RATE() {
			return R41_NOMINAL_INTEREST_RATE;
		}

		public void setR41_NOMINAL_INTEREST_RATE(String r41_NOMINAL_INTEREST_RATE) {
			R41_NOMINAL_INTEREST_RATE = r41_NOMINAL_INTEREST_RATE;
		}

		public String getR41_AVG_EFFECTIVE_RATE() {
			return R41_AVG_EFFECTIVE_RATE;
		}

		public void setR41_AVG_EFFECTIVE_RATE(String r41_AVG_EFFECTIVE_RATE) {
			R41_AVG_EFFECTIVE_RATE = r41_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR41_VOLUME() {
			return R41_VOLUME;
		}

		public void setR41_VOLUME(BigDecimal r41_VOLUME) {
			R41_VOLUME = r41_VOLUME;
		}

		public String getR42_LENDING() {
			return R42_LENDING;
		}

		public void setR42_LENDING(String r42_LENDING) {
			R42_LENDING = r42_LENDING;
		}

		public String getR42_NOMINAL_INTEREST_RATE() {
			return R42_NOMINAL_INTEREST_RATE;
		}

		public void setR42_NOMINAL_INTEREST_RATE(String r42_NOMINAL_INTEREST_RATE) {
			R42_NOMINAL_INTEREST_RATE = r42_NOMINAL_INTEREST_RATE;
		}

		public String getR42_AVG_EFFECTIVE_RATE() {
			return R42_AVG_EFFECTIVE_RATE;
		}

		public void setR42_AVG_EFFECTIVE_RATE(String r42_AVG_EFFECTIVE_RATE) {
			R42_AVG_EFFECTIVE_RATE = r42_AVG_EFFECTIVE_RATE;
		}

		public BigDecimal getR42_VOLUME() {
			return R42_VOLUME;
		}

		public void setR42_VOLUME(BigDecimal r42_VOLUME) {
			R42_VOLUME = r42_VOLUME;
		}

		public Date getReport_date() {
			return report_date;
		}

		public void setReport_date(Date report_date) {
			this.report_date = report_date;
		}

		public BigDecimal getReport_version() {
			return report_version;
		}

		public void setReport_version(BigDecimal report_version) {
			this.report_version = report_version;
		}

		public Date getReportResubDate() {
			return reportResubDate;
		}

		public void setReportResubDate(Date reportResubDate) {
			this.reportResubDate = reportResubDate;
		}

		public String getReport_frequency() {
			return report_frequency;
		}

		public void setReport_frequency(String report_frequency) {
			this.report_frequency = report_frequency;
		}

		public String getReport_code() {
			return report_code;
		}

		public void setReport_code(String report_code) {
			this.report_code = report_code;
		}

		public String getReport_desc() {
			return report_desc;
		}

		public void setReport_desc(String report_desc) {
			this.report_desc = report_desc;
		}

		public String getEntity_flg() {
			return entity_flg;
		}

		public void setEntity_flg(String entity_flg) {
			this.entity_flg = entity_flg;
		}

		public String getModify_flg() {
			return modify_flg;
		}

		public void setModify_flg(String modify_flg) {
			this.modify_flg = modify_flg;
		}

		public String getDel_flg() {
			return del_flg;
		}

		public void setDel_flg(String del_flg) {
			this.del_flg = del_flg;
		}
	}

	class M_INT_RATESSummaryRowMapper implements RowMapper<M_INT_RATES_Summary_Entity> {
		@Override
		public M_INT_RATES_Summary_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_INT_RATES_Summary_Entity obj = new M_INT_RATES_Summary_Entity();
			obj.setReportDate(rs.getDate("REPORT_DATE"));
			obj.setReportVersion(rs.getBigDecimal("REPORT_VERSION"));
			obj.setReport_frequency(rs.getString("REPORT_FREQUENCY"));
			obj.setReport_code(rs.getString("REPORT_CODE"));
			obj.setReport_desc(rs.getString("REPORT_DESC"));
			obj.setEntity_flg(rs.getString("ENTITY_FLG"));
			obj.setModify_flg(rs.getString("MODIFY_FLG"));
			obj.setDel_flg(rs.getString("DEL_FLG"));
			obj.setR11_LENDING(rs.getString("R11_LENDING"));
			obj.setR11_NOMINAL_INTEREST_RATE(rs.getString("R11_NOMINAL_INTEREST_RATE"));
			obj.setR11_AVG_EFFECTIVE_RATE(rs.getString("R11_AVG_EFFECTIVE_RATE"));
			obj.setR11_VOLUME(rs.getBigDecimal("R11_VOLUME"));
			obj.setR12_LENDING(rs.getString("R12_LENDING"));
			obj.setR12_NOMINAL_INTEREST_RATE(rs.getString("R12_NOMINAL_INTEREST_RATE"));
			obj.setR12_AVG_EFFECTIVE_RATE(rs.getString("R12_AVG_EFFECTIVE_RATE"));
			obj.setR12_VOLUME(rs.getBigDecimal("R12_VOLUME"));
			obj.setR13_LENDING(rs.getString("R13_LENDING"));
			obj.setR13_NOMINAL_INTEREST_RATE(rs.getString("R13_NOMINAL_INTEREST_RATE"));
			obj.setR13_AVG_EFFECTIVE_RATE(rs.getString("R13_AVG_EFFECTIVE_RATE"));
			obj.setR13_VOLUME(rs.getBigDecimal("R13_VOLUME"));
			obj.setR14_LENDING(rs.getString("R14_LENDING"));
			obj.setR14_NOMINAL_INTEREST_RATE(rs.getString("R14_NOMINAL_INTEREST_RATE"));
			obj.setR14_AVG_EFFECTIVE_RATE(rs.getString("R14_AVG_EFFECTIVE_RATE"));
			obj.setR14_VOLUME(rs.getBigDecimal("R14_VOLUME"));
			obj.setR15_LENDING(rs.getString("R15_LENDING"));
			obj.setR15_NOMINAL_INTEREST_RATE(rs.getString("R15_NOMINAL_INTEREST_RATE"));
			obj.setR15_AVG_EFFECTIVE_RATE(rs.getString("R15_AVG_EFFECTIVE_RATE"));
			obj.setR15_VOLUME(rs.getBigDecimal("R15_VOLUME"));
			obj.setR16_LENDING(rs.getString("R16_LENDING"));
			obj.setR16_NOMINAL_INTEREST_RATE(rs.getString("R16_NOMINAL_INTEREST_RATE"));
			obj.setR16_AVG_EFFECTIVE_RATE(rs.getString("R16_AVG_EFFECTIVE_RATE"));
			obj.setR16_VOLUME(rs.getBigDecimal("R16_VOLUME"));
			obj.setR17_LENDING(rs.getString("R17_LENDING"));
			obj.setR17_NOMINAL_INTEREST_RATE(rs.getString("R17_NOMINAL_INTEREST_RATE"));
			obj.setR17_AVG_EFFECTIVE_RATE(rs.getString("R17_AVG_EFFECTIVE_RATE"));
			obj.setR17_VOLUME(rs.getBigDecimal("R17_VOLUME"));
			obj.setR18_LENDING(rs.getString("R18_LENDING"));
			obj.setR18_NOMINAL_INTEREST_RATE(rs.getString("R18_NOMINAL_INTEREST_RATE"));
			obj.setR18_AVG_EFFECTIVE_RATE(rs.getString("R18_AVG_EFFECTIVE_RATE"));
			obj.setR18_VOLUME(rs.getBigDecimal("R18_VOLUME"));
			obj.setR19_LENDING(rs.getString("R19_LENDING"));
			obj.setR19_NOMINAL_INTEREST_RATE(rs.getString("R19_NOMINAL_INTEREST_RATE"));
			obj.setR19_AVG_EFFECTIVE_RATE(rs.getString("R19_AVG_EFFECTIVE_RATE"));
			obj.setR19_VOLUME(rs.getBigDecimal("R19_VOLUME"));
			obj.setR20_LENDING(rs.getString("R20_LENDING"));
			obj.setR20_NOMINAL_INTEREST_RATE(rs.getString("R20_NOMINAL_INTEREST_RATE"));
			obj.setR20_AVG_EFFECTIVE_RATE(rs.getString("R20_AVG_EFFECTIVE_RATE"));
			obj.setR20_VOLUME(rs.getBigDecimal("R20_VOLUME"));
			obj.setR21_LENDING(rs.getString("R21_LENDING"));
			obj.setR21_NOMINAL_INTEREST_RATE(rs.getString("R21_NOMINAL_INTEREST_RATE"));
			obj.setR21_AVG_EFFECTIVE_RATE(rs.getString("R21_AVG_EFFECTIVE_RATE"));
			obj.setR21_VOLUME(rs.getBigDecimal("R21_VOLUME"));
			obj.setR22_LENDING(rs.getString("R22_LENDING"));
			obj.setR22_NOMINAL_INTEREST_RATE(rs.getString("R22_NOMINAL_INTEREST_RATE"));
			obj.setR22_AVG_EFFECTIVE_RATE(rs.getString("R22_AVG_EFFECTIVE_RATE"));
			obj.setR22_VOLUME(rs.getBigDecimal("R22_VOLUME"));
			obj.setR23_LENDING(rs.getString("R23_LENDING"));
			obj.setR23_NOMINAL_INTEREST_RATE(rs.getString("R23_NOMINAL_INTEREST_RATE"));
			obj.setR23_AVG_EFFECTIVE_RATE(rs.getString("R23_AVG_EFFECTIVE_RATE"));
			obj.setR23_VOLUME(rs.getBigDecimal("R23_VOLUME"));
			obj.setR24_LENDING(rs.getString("R24_LENDING"));
			obj.setR24_NOMINAL_INTEREST_RATE(rs.getString("R24_NOMINAL_INTEREST_RATE"));
			obj.setR24_AVG_EFFECTIVE_RATE(rs.getString("R24_AVG_EFFECTIVE_RATE"));
			obj.setR24_VOLUME(rs.getBigDecimal("R24_VOLUME"));
			obj.setR25_LENDING(rs.getString("R25_LENDING"));
			obj.setR25_NOMINAL_INTEREST_RATE(rs.getString("R25_NOMINAL_INTEREST_RATE"));
			obj.setR25_AVG_EFFECTIVE_RATE(rs.getString("R25_AVG_EFFECTIVE_RATE"));
			obj.setR25_VOLUME(rs.getBigDecimal("R25_VOLUME"));
			obj.setR26_LENDING(rs.getString("R26_LENDING"));
			obj.setR26_NOMINAL_INTEREST_RATE(rs.getString("R26_NOMINAL_INTEREST_RATE"));
			obj.setR26_AVG_EFFECTIVE_RATE(rs.getString("R26_AVG_EFFECTIVE_RATE"));
			obj.setR26_VOLUME(rs.getBigDecimal("R26_VOLUME"));
			obj.setR27_LENDING(rs.getString("R27_LENDING"));
			obj.setR27_NOMINAL_INTEREST_RATE(rs.getString("R27_NOMINAL_INTEREST_RATE"));
			obj.setR27_AVG_EFFECTIVE_RATE(rs.getString("R27_AVG_EFFECTIVE_RATE"));
			obj.setR27_VOLUME(rs.getBigDecimal("R27_VOLUME"));
			obj.setR28_LENDING(rs.getString("R28_LENDING"));
			obj.setR28_NOMINAL_INTEREST_RATE(rs.getString("R28_NOMINAL_INTEREST_RATE"));
			obj.setR28_AVG_EFFECTIVE_RATE(rs.getString("R28_AVG_EFFECTIVE_RATE"));
			obj.setR28_VOLUME(rs.getBigDecimal("R28_VOLUME"));
			obj.setR29_LENDING(rs.getString("R29_LENDING"));
			obj.setR29_NOMINAL_INTEREST_RATE(rs.getString("R29_NOMINAL_INTEREST_RATE"));
			obj.setR29_AVG_EFFECTIVE_RATE(rs.getString("R29_AVG_EFFECTIVE_RATE"));
			obj.setR29_VOLUME(rs.getBigDecimal("R29_VOLUME"));
			obj.setR30_LENDING(rs.getString("R30_LENDING"));
			obj.setR30_NOMINAL_INTEREST_RATE(rs.getString("R30_NOMINAL_INTEREST_RATE"));
			obj.setR30_AVG_EFFECTIVE_RATE(rs.getString("R30_AVG_EFFECTIVE_RATE"));
			obj.setR30_VOLUME(rs.getBigDecimal("R30_VOLUME"));
			obj.setR31_LENDING(rs.getString("R31_LENDING"));
			obj.setR31_NOMINAL_INTEREST_RATE(rs.getString("R31_NOMINAL_INTEREST_RATE"));
			obj.setR31_AVG_EFFECTIVE_RATE(rs.getString("R31_AVG_EFFECTIVE_RATE"));
			obj.setR31_VOLUME(rs.getBigDecimal("R31_VOLUME"));
			obj.setR32_LENDING(rs.getString("R32_LENDING"));
			obj.setR32_NOMINAL_INTEREST_RATE(rs.getString("R32_NOMINAL_INTEREST_RATE"));
			obj.setR32_AVG_EFFECTIVE_RATE(rs.getString("R32_AVG_EFFECTIVE_RATE"));
			obj.setR32_VOLUME(rs.getBigDecimal("R32_VOLUME"));
			obj.setR33_LENDING(rs.getString("R33_LENDING"));
			obj.setR33_NOMINAL_INTEREST_RATE(rs.getString("R33_NOMINAL_INTEREST_RATE"));
			obj.setR33_AVG_EFFECTIVE_RATE(rs.getString("R33_AVG_EFFECTIVE_RATE"));
			obj.setR33_VOLUME(rs.getBigDecimal("R33_VOLUME"));
			obj.setR34_LENDING(rs.getString("R34_LENDING"));
			obj.setR34_NOMINAL_INTEREST_RATE(rs.getString("R34_NOMINAL_INTEREST_RATE"));
			obj.setR34_AVG_EFFECTIVE_RATE(rs.getString("R34_AVG_EFFECTIVE_RATE"));
			obj.setR34_VOLUME(rs.getBigDecimal("R34_VOLUME"));
			obj.setR35_LENDING(rs.getString("R35_LENDING"));
			obj.setR35_NOMINAL_INTEREST_RATE(rs.getString("R35_NOMINAL_INTEREST_RATE"));
			obj.setR35_AVG_EFFECTIVE_RATE(rs.getString("R35_AVG_EFFECTIVE_RATE"));
			obj.setR35_VOLUME(rs.getBigDecimal("R35_VOLUME"));
			obj.setR36_LENDING(rs.getString("R36_LENDING"));
			obj.setR36_NOMINAL_INTEREST_RATE(rs.getString("R36_NOMINAL_INTEREST_RATE"));
			obj.setR36_AVG_EFFECTIVE_RATE(rs.getString("R36_AVG_EFFECTIVE_RATE"));
			obj.setR36_VOLUME(rs.getBigDecimal("R36_VOLUME"));
			obj.setR37_LENDING(rs.getString("R37_LENDING"));
			obj.setR37_NOMINAL_INTEREST_RATE(rs.getString("R37_NOMINAL_INTEREST_RATE"));
			obj.setR37_AVG_EFFECTIVE_RATE(rs.getString("R37_AVG_EFFECTIVE_RATE"));
			obj.setR37_VOLUME(rs.getBigDecimal("R37_VOLUME"));
			obj.setR38_LENDING(rs.getString("R38_LENDING"));
			obj.setR38_NOMINAL_INTEREST_RATE(rs.getString("R38_NOMINAL_INTEREST_RATE"));
			obj.setR38_AVG_EFFECTIVE_RATE(rs.getString("R38_AVG_EFFECTIVE_RATE"));
			obj.setR38_VOLUME(rs.getBigDecimal("R38_VOLUME"));
			obj.setR39_LENDING(rs.getString("R39_LENDING"));
			obj.setR39_NOMINAL_INTEREST_RATE(rs.getString("R39_NOMINAL_INTEREST_RATE"));
			obj.setR39_AVG_EFFECTIVE_RATE(rs.getString("R39_AVG_EFFECTIVE_RATE"));
			obj.setR39_VOLUME(rs.getBigDecimal("R39_VOLUME"));
			obj.setR40_LENDING(rs.getString("R40_LENDING"));
			obj.setR40_NOMINAL_INTEREST_RATE(rs.getString("R40_NOMINAL_INTEREST_RATE"));
			obj.setR40_AVG_EFFECTIVE_RATE(rs.getString("R40_AVG_EFFECTIVE_RATE"));
			obj.setR40_VOLUME(rs.getBigDecimal("R40_VOLUME"));
			obj.setR41_LENDING(rs.getString("R41_LENDING"));
			obj.setR41_NOMINAL_INTEREST_RATE(rs.getString("R41_NOMINAL_INTEREST_RATE"));
			obj.setR41_AVG_EFFECTIVE_RATE(rs.getString("R41_AVG_EFFECTIVE_RATE"));
			obj.setR41_VOLUME(rs.getBigDecimal("R41_VOLUME"));
			obj.setR42_LENDING(rs.getString("R42_LENDING"));
			obj.setR42_NOMINAL_INTEREST_RATE(rs.getString("R42_NOMINAL_INTEREST_RATE"));
			obj.setR42_AVG_EFFECTIVE_RATE(rs.getString("R42_AVG_EFFECTIVE_RATE"));
			obj.setR42_VOLUME(rs.getBigDecimal("R42_VOLUME"));
			return obj;
		}
	}

	class M_INT_RATESDetailRowMapper implements RowMapper<M_INT_RATES_Detail_Entity> {
		@Override
		public M_INT_RATES_Detail_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_INT_RATES_Detail_Entity obj = new M_INT_RATES_Detail_Entity();
			obj.setReport_date(rs.getDate("REPORT_DATE"));
			obj.setReport_version(rs.getBigDecimal("REPORT_VERSION"));
			obj.setReport_frequency(rs.getString("REPORT_FREQUENCY"));
			obj.setReport_code(rs.getString("REPORT_CODE"));
			obj.setReport_desc(rs.getString("REPORT_DESC"));
			obj.setEntity_flg(rs.getString("ENTITY_FLG"));
			obj.setModify_flg(rs.getString("MODIFY_FLG"));
			obj.setDel_flg(rs.getString("DEL_FLG"));
			obj.setR11_LENDING(rs.getString("R11_LENDING"));
			obj.setR11_NOMINAL_INTEREST_RATE(rs.getString("R11_NOMINAL_INTEREST_RATE"));
			obj.setR11_AVG_EFFECTIVE_RATE(rs.getString("R11_AVG_EFFECTIVE_RATE"));
			obj.setR11_VOLUME(rs.getBigDecimal("R11_VOLUME"));
			obj.setR12_LENDING(rs.getString("R12_LENDING"));
			obj.setR12_NOMINAL_INTEREST_RATE(rs.getString("R12_NOMINAL_INTEREST_RATE"));
			obj.setR12_AVG_EFFECTIVE_RATE(rs.getString("R12_AVG_EFFECTIVE_RATE"));
			obj.setR12_VOLUME(rs.getBigDecimal("R12_VOLUME"));
			obj.setR13_LENDING(rs.getString("R13_LENDING"));
			obj.setR13_NOMINAL_INTEREST_RATE(rs.getString("R13_NOMINAL_INTEREST_RATE"));
			obj.setR13_AVG_EFFECTIVE_RATE(rs.getString("R13_AVG_EFFECTIVE_RATE"));
			obj.setR13_VOLUME(rs.getBigDecimal("R13_VOLUME"));
			obj.setR14_LENDING(rs.getString("R14_LENDING"));
			obj.setR14_NOMINAL_INTEREST_RATE(rs.getString("R14_NOMINAL_INTEREST_RATE"));
			obj.setR14_AVG_EFFECTIVE_RATE(rs.getString("R14_AVG_EFFECTIVE_RATE"));
			obj.setR14_VOLUME(rs.getBigDecimal("R14_VOLUME"));
			obj.setR15_LENDING(rs.getString("R15_LENDING"));
			obj.setR15_NOMINAL_INTEREST_RATE(rs.getString("R15_NOMINAL_INTEREST_RATE"));
			obj.setR15_AVG_EFFECTIVE_RATE(rs.getString("R15_AVG_EFFECTIVE_RATE"));
			obj.setR15_VOLUME(rs.getBigDecimal("R15_VOLUME"));
			obj.setR16_LENDING(rs.getString("R16_LENDING"));
			obj.setR16_NOMINAL_INTEREST_RATE(rs.getString("R16_NOMINAL_INTEREST_RATE"));
			obj.setR16_AVG_EFFECTIVE_RATE(rs.getString("R16_AVG_EFFECTIVE_RATE"));
			obj.setR16_VOLUME(rs.getBigDecimal("R16_VOLUME"));
			obj.setR17_LENDING(rs.getString("R17_LENDING"));
			obj.setR17_NOMINAL_INTEREST_RATE(rs.getString("R17_NOMINAL_INTEREST_RATE"));
			obj.setR17_AVG_EFFECTIVE_RATE(rs.getString("R17_AVG_EFFECTIVE_RATE"));
			obj.setR17_VOLUME(rs.getBigDecimal("R17_VOLUME"));
			obj.setR18_LENDING(rs.getString("R18_LENDING"));
			obj.setR18_NOMINAL_INTEREST_RATE(rs.getString("R18_NOMINAL_INTEREST_RATE"));
			obj.setR18_AVG_EFFECTIVE_RATE(rs.getString("R18_AVG_EFFECTIVE_RATE"));
			obj.setR18_VOLUME(rs.getBigDecimal("R18_VOLUME"));
			obj.setR19_LENDING(rs.getString("R19_LENDING"));
			obj.setR19_NOMINAL_INTEREST_RATE(rs.getString("R19_NOMINAL_INTEREST_RATE"));
			obj.setR19_AVG_EFFECTIVE_RATE(rs.getString("R19_AVG_EFFECTIVE_RATE"));
			obj.setR19_VOLUME(rs.getBigDecimal("R19_VOLUME"));
			obj.setR20_LENDING(rs.getString("R20_LENDING"));
			obj.setR20_NOMINAL_INTEREST_RATE(rs.getString("R20_NOMINAL_INTEREST_RATE"));
			obj.setR20_AVG_EFFECTIVE_RATE(rs.getString("R20_AVG_EFFECTIVE_RATE"));
			obj.setR20_VOLUME(rs.getBigDecimal("R20_VOLUME"));
			obj.setR21_LENDING(rs.getString("R21_LENDING"));
			obj.setR21_NOMINAL_INTEREST_RATE(rs.getString("R21_NOMINAL_INTEREST_RATE"));
			obj.setR21_AVG_EFFECTIVE_RATE(rs.getString("R21_AVG_EFFECTIVE_RATE"));
			obj.setR21_VOLUME(rs.getBigDecimal("R21_VOLUME"));
			obj.setR22_LENDING(rs.getString("R22_LENDING"));
			obj.setR22_NOMINAL_INTEREST_RATE(rs.getString("R22_NOMINAL_INTEREST_RATE"));
			obj.setR22_AVG_EFFECTIVE_RATE(rs.getString("R22_AVG_EFFECTIVE_RATE"));
			obj.setR22_VOLUME(rs.getBigDecimal("R22_VOLUME"));
			obj.setR23_LENDING(rs.getString("R23_LENDING"));
			obj.setR23_NOMINAL_INTEREST_RATE(rs.getString("R23_NOMINAL_INTEREST_RATE"));
			obj.setR23_AVG_EFFECTIVE_RATE(rs.getString("R23_AVG_EFFECTIVE_RATE"));
			obj.setR23_VOLUME(rs.getBigDecimal("R23_VOLUME"));
			obj.setR24_LENDING(rs.getString("R24_LENDING"));
			obj.setR24_NOMINAL_INTEREST_RATE(rs.getString("R24_NOMINAL_INTEREST_RATE"));
			obj.setR24_AVG_EFFECTIVE_RATE(rs.getString("R24_AVG_EFFECTIVE_RATE"));
			obj.setR24_VOLUME(rs.getBigDecimal("R24_VOLUME"));
			obj.setR25_LENDING(rs.getString("R25_LENDING"));
			obj.setR25_NOMINAL_INTEREST_RATE(rs.getString("R25_NOMINAL_INTEREST_RATE"));
			obj.setR25_AVG_EFFECTIVE_RATE(rs.getString("R25_AVG_EFFECTIVE_RATE"));
			obj.setR25_VOLUME(rs.getBigDecimal("R25_VOLUME"));
			obj.setR26_LENDING(rs.getString("R26_LENDING"));
			obj.setR26_NOMINAL_INTEREST_RATE(rs.getString("R26_NOMINAL_INTEREST_RATE"));
			obj.setR26_AVG_EFFECTIVE_RATE(rs.getString("R26_AVG_EFFECTIVE_RATE"));
			obj.setR26_VOLUME(rs.getBigDecimal("R26_VOLUME"));
			obj.setR27_LENDING(rs.getString("R27_LENDING"));
			obj.setR27_NOMINAL_INTEREST_RATE(rs.getString("R27_NOMINAL_INTEREST_RATE"));
			obj.setR27_AVG_EFFECTIVE_RATE(rs.getString("R27_AVG_EFFECTIVE_RATE"));
			obj.setR27_VOLUME(rs.getBigDecimal("R27_VOLUME"));
			obj.setR28_LENDING(rs.getString("R28_LENDING"));
			obj.setR28_NOMINAL_INTEREST_RATE(rs.getString("R28_NOMINAL_INTEREST_RATE"));
			obj.setR28_AVG_EFFECTIVE_RATE(rs.getString("R28_AVG_EFFECTIVE_RATE"));
			obj.setR28_VOLUME(rs.getBigDecimal("R28_VOLUME"));
			obj.setR29_LENDING(rs.getString("R29_LENDING"));
			obj.setR29_NOMINAL_INTEREST_RATE(rs.getString("R29_NOMINAL_INTEREST_RATE"));
			obj.setR29_AVG_EFFECTIVE_RATE(rs.getString("R29_AVG_EFFECTIVE_RATE"));
			obj.setR29_VOLUME(rs.getBigDecimal("R29_VOLUME"));
			obj.setR30_LENDING(rs.getString("R30_LENDING"));
			obj.setR30_NOMINAL_INTEREST_RATE(rs.getString("R30_NOMINAL_INTEREST_RATE"));
			obj.setR30_AVG_EFFECTIVE_RATE(rs.getString("R30_AVG_EFFECTIVE_RATE"));
			obj.setR30_VOLUME(rs.getBigDecimal("R30_VOLUME"));
			obj.setR31_LENDING(rs.getString("R31_LENDING"));
			obj.setR31_NOMINAL_INTEREST_RATE(rs.getString("R31_NOMINAL_INTEREST_RATE"));
			obj.setR31_AVG_EFFECTIVE_RATE(rs.getString("R31_AVG_EFFECTIVE_RATE"));
			obj.setR31_VOLUME(rs.getBigDecimal("R31_VOLUME"));
			obj.setR32_LENDING(rs.getString("R32_LENDING"));
			obj.setR32_NOMINAL_INTEREST_RATE(rs.getString("R32_NOMINAL_INTEREST_RATE"));
			obj.setR32_AVG_EFFECTIVE_RATE(rs.getString("R32_AVG_EFFECTIVE_RATE"));
			obj.setR32_VOLUME(rs.getBigDecimal("R32_VOLUME"));
			obj.setR33_LENDING(rs.getString("R33_LENDING"));
			obj.setR33_NOMINAL_INTEREST_RATE(rs.getString("R33_NOMINAL_INTEREST_RATE"));
			obj.setR33_AVG_EFFECTIVE_RATE(rs.getString("R33_AVG_EFFECTIVE_RATE"));
			obj.setR33_VOLUME(rs.getBigDecimal("R33_VOLUME"));
			obj.setR34_LENDING(rs.getString("R34_LENDING"));
			obj.setR34_NOMINAL_INTEREST_RATE(rs.getString("R34_NOMINAL_INTEREST_RATE"));
			obj.setR34_AVG_EFFECTIVE_RATE(rs.getString("R34_AVG_EFFECTIVE_RATE"));
			obj.setR34_VOLUME(rs.getBigDecimal("R34_VOLUME"));
			obj.setR35_LENDING(rs.getString("R35_LENDING"));
			obj.setR35_NOMINAL_INTEREST_RATE(rs.getString("R35_NOMINAL_INTEREST_RATE"));
			obj.setR35_AVG_EFFECTIVE_RATE(rs.getString("R35_AVG_EFFECTIVE_RATE"));
			obj.setR35_VOLUME(rs.getBigDecimal("R35_VOLUME"));
			obj.setR36_LENDING(rs.getString("R36_LENDING"));
			obj.setR36_NOMINAL_INTEREST_RATE(rs.getString("R36_NOMINAL_INTEREST_RATE"));
			obj.setR36_AVG_EFFECTIVE_RATE(rs.getString("R36_AVG_EFFECTIVE_RATE"));
			obj.setR36_VOLUME(rs.getBigDecimal("R36_VOLUME"));
			obj.setR37_LENDING(rs.getString("R37_LENDING"));
			obj.setR37_NOMINAL_INTEREST_RATE(rs.getString("R37_NOMINAL_INTEREST_RATE"));
			obj.setR37_AVG_EFFECTIVE_RATE(rs.getString("R37_AVG_EFFECTIVE_RATE"));
			obj.setR37_VOLUME(rs.getBigDecimal("R37_VOLUME"));
			obj.setR38_LENDING(rs.getString("R38_LENDING"));
			obj.setR38_NOMINAL_INTEREST_RATE(rs.getString("R38_NOMINAL_INTEREST_RATE"));
			obj.setR38_AVG_EFFECTIVE_RATE(rs.getString("R38_AVG_EFFECTIVE_RATE"));
			obj.setR38_VOLUME(rs.getBigDecimal("R38_VOLUME"));
			obj.setR39_LENDING(rs.getString("R39_LENDING"));
			obj.setR39_NOMINAL_INTEREST_RATE(rs.getString("R39_NOMINAL_INTEREST_RATE"));
			obj.setR39_AVG_EFFECTIVE_RATE(rs.getString("R39_AVG_EFFECTIVE_RATE"));
			obj.setR39_VOLUME(rs.getBigDecimal("R39_VOLUME"));
			obj.setR40_LENDING(rs.getString("R40_LENDING"));
			obj.setR40_NOMINAL_INTEREST_RATE(rs.getString("R40_NOMINAL_INTEREST_RATE"));
			obj.setR40_AVG_EFFECTIVE_RATE(rs.getString("R40_AVG_EFFECTIVE_RATE"));
			obj.setR40_VOLUME(rs.getBigDecimal("R40_VOLUME"));
			obj.setR41_LENDING(rs.getString("R41_LENDING"));
			obj.setR41_NOMINAL_INTEREST_RATE(rs.getString("R41_NOMINAL_INTEREST_RATE"));
			obj.setR41_AVG_EFFECTIVE_RATE(rs.getString("R41_AVG_EFFECTIVE_RATE"));
			obj.setR41_VOLUME(rs.getBigDecimal("R41_VOLUME"));
			obj.setR42_LENDING(rs.getString("R42_LENDING"));
			obj.setR42_NOMINAL_INTEREST_RATE(rs.getString("R42_NOMINAL_INTEREST_RATE"));
			obj.setR42_AVG_EFFECTIVE_RATE(rs.getString("R42_AVG_EFFECTIVE_RATE"));
			obj.setR42_VOLUME(rs.getBigDecimal("R42_VOLUME"));
			return obj;
		}
	}

	class M_INT_RATESArchivalSummaryRowMapper implements RowMapper<M_INT_RATES_Archival_Summary_Entity> {
		@Override
		public M_INT_RATES_Archival_Summary_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_INT_RATES_Archival_Summary_Entity obj = new M_INT_RATES_Archival_Summary_Entity();
			obj.setReport_date(rs.getDate("REPORT_DATE"));
			obj.setReport_version(rs.getBigDecimal("REPORT_VERSION"));
			obj.setReportResubDate(rs.getDate("REPORT_RESUBDATE"));
			obj.setReport_frequency(rs.getString("REPORT_FREQUENCY"));
			obj.setReport_code(rs.getString("REPORT_CODE"));
			obj.setReport_desc(rs.getString("REPORT_DESC"));
			obj.setEntity_flg(rs.getString("ENTITY_FLG"));
			obj.setModify_flg(rs.getString("MODIFY_FLG"));
			obj.setDel_flg(rs.getString("DEL_FLG"));
			obj.setR11_LENDING(rs.getString("R11_LENDING"));
			obj.setR11_NOMINAL_INTEREST_RATE(rs.getString("R11_NOMINAL_INTEREST_RATE"));
			obj.setR11_AVG_EFFECTIVE_RATE(rs.getString("R11_AVG_EFFECTIVE_RATE"));
			obj.setR11_VOLUME(rs.getBigDecimal("R11_VOLUME"));
			obj.setR12_LENDING(rs.getString("R12_LENDING"));
			obj.setR12_NOMINAL_INTEREST_RATE(rs.getString("R12_NOMINAL_INTEREST_RATE"));
			obj.setR12_AVG_EFFECTIVE_RATE(rs.getString("R12_AVG_EFFECTIVE_RATE"));
			obj.setR12_VOLUME(rs.getBigDecimal("R12_VOLUME"));
			obj.setR13_LENDING(rs.getString("R13_LENDING"));
			obj.setR13_NOMINAL_INTEREST_RATE(rs.getString("R13_NOMINAL_INTEREST_RATE"));
			obj.setR13_AVG_EFFECTIVE_RATE(rs.getString("R13_AVG_EFFECTIVE_RATE"));
			obj.setR13_VOLUME(rs.getBigDecimal("R13_VOLUME"));
			obj.setR14_LENDING(rs.getString("R14_LENDING"));
			obj.setR14_NOMINAL_INTEREST_RATE(rs.getString("R14_NOMINAL_INTEREST_RATE"));
			obj.setR14_AVG_EFFECTIVE_RATE(rs.getString("R14_AVG_EFFECTIVE_RATE"));
			obj.setR14_VOLUME(rs.getBigDecimal("R14_VOLUME"));
			obj.setR15_LENDING(rs.getString("R15_LENDING"));
			obj.setR15_NOMINAL_INTEREST_RATE(rs.getString("R15_NOMINAL_INTEREST_RATE"));
			obj.setR15_AVG_EFFECTIVE_RATE(rs.getString("R15_AVG_EFFECTIVE_RATE"));
			obj.setR15_VOLUME(rs.getBigDecimal("R15_VOLUME"));
			obj.setR16_LENDING(rs.getString("R16_LENDING"));
			obj.setR16_NOMINAL_INTEREST_RATE(rs.getString("R16_NOMINAL_INTEREST_RATE"));
			obj.setR16_AVG_EFFECTIVE_RATE(rs.getString("R16_AVG_EFFECTIVE_RATE"));
			obj.setR16_VOLUME(rs.getBigDecimal("R16_VOLUME"));
			obj.setR17_LENDING(rs.getString("R17_LENDING"));
			obj.setR17_NOMINAL_INTEREST_RATE(rs.getString("R17_NOMINAL_INTEREST_RATE"));
			obj.setR17_AVG_EFFECTIVE_RATE(rs.getString("R17_AVG_EFFECTIVE_RATE"));
			obj.setR17_VOLUME(rs.getBigDecimal("R17_VOLUME"));
			obj.setR18_LENDING(rs.getString("R18_LENDING"));
			obj.setR18_NOMINAL_INTEREST_RATE(rs.getString("R18_NOMINAL_INTEREST_RATE"));
			obj.setR18_AVG_EFFECTIVE_RATE(rs.getString("R18_AVG_EFFECTIVE_RATE"));
			obj.setR18_VOLUME(rs.getBigDecimal("R18_VOLUME"));
			obj.setR19_LENDING(rs.getString("R19_LENDING"));
			obj.setR19_NOMINAL_INTEREST_RATE(rs.getString("R19_NOMINAL_INTEREST_RATE"));
			obj.setR19_AVG_EFFECTIVE_RATE(rs.getString("R19_AVG_EFFECTIVE_RATE"));
			obj.setR19_VOLUME(rs.getBigDecimal("R19_VOLUME"));
			obj.setR20_LENDING(rs.getString("R20_LENDING"));
			obj.setR20_NOMINAL_INTEREST_RATE(rs.getString("R20_NOMINAL_INTEREST_RATE"));
			obj.setR20_AVG_EFFECTIVE_RATE(rs.getString("R20_AVG_EFFECTIVE_RATE"));
			obj.setR20_VOLUME(rs.getBigDecimal("R20_VOLUME"));
			obj.setR21_LENDING(rs.getString("R21_LENDING"));
			obj.setR21_NOMINAL_INTEREST_RATE(rs.getString("R21_NOMINAL_INTEREST_RATE"));
			obj.setR21_AVG_EFFECTIVE_RATE(rs.getString("R21_AVG_EFFECTIVE_RATE"));
			obj.setR21_VOLUME(rs.getBigDecimal("R21_VOLUME"));
			obj.setR22_LENDING(rs.getString("R22_LENDING"));
			obj.setR22_NOMINAL_INTEREST_RATE(rs.getString("R22_NOMINAL_INTEREST_RATE"));
			obj.setR22_AVG_EFFECTIVE_RATE(rs.getString("R22_AVG_EFFECTIVE_RATE"));
			obj.setR22_VOLUME(rs.getBigDecimal("R22_VOLUME"));
			obj.setR23_LENDING(rs.getString("R23_LENDING"));
			obj.setR23_NOMINAL_INTEREST_RATE(rs.getString("R23_NOMINAL_INTEREST_RATE"));
			obj.setR23_AVG_EFFECTIVE_RATE(rs.getString("R23_AVG_EFFECTIVE_RATE"));
			obj.setR23_VOLUME(rs.getBigDecimal("R23_VOLUME"));
			obj.setR24_LENDING(rs.getString("R24_LENDING"));
			obj.setR24_NOMINAL_INTEREST_RATE(rs.getString("R24_NOMINAL_INTEREST_RATE"));
			obj.setR24_AVG_EFFECTIVE_RATE(rs.getString("R24_AVG_EFFECTIVE_RATE"));
			obj.setR24_VOLUME(rs.getBigDecimal("R24_VOLUME"));
			obj.setR25_LENDING(rs.getString("R25_LENDING"));
			obj.setR25_NOMINAL_INTEREST_RATE(rs.getString("R25_NOMINAL_INTEREST_RATE"));
			obj.setR25_AVG_EFFECTIVE_RATE(rs.getString("R25_AVG_EFFECTIVE_RATE"));
			obj.setR25_VOLUME(rs.getBigDecimal("R25_VOLUME"));
			obj.setR26_LENDING(rs.getString("R26_LENDING"));
			obj.setR26_NOMINAL_INTEREST_RATE(rs.getString("R26_NOMINAL_INTEREST_RATE"));
			obj.setR26_AVG_EFFECTIVE_RATE(rs.getString("R26_AVG_EFFECTIVE_RATE"));
			obj.setR26_VOLUME(rs.getBigDecimal("R26_VOLUME"));
			obj.setR27_LENDING(rs.getString("R27_LENDING"));
			obj.setR27_NOMINAL_INTEREST_RATE(rs.getString("R27_NOMINAL_INTEREST_RATE"));
			obj.setR27_AVG_EFFECTIVE_RATE(rs.getString("R27_AVG_EFFECTIVE_RATE"));
			obj.setR27_VOLUME(rs.getBigDecimal("R27_VOLUME"));
			obj.setR28_LENDING(rs.getString("R28_LENDING"));
			obj.setR28_NOMINAL_INTEREST_RATE(rs.getString("R28_NOMINAL_INTEREST_RATE"));
			obj.setR28_AVG_EFFECTIVE_RATE(rs.getString("R28_AVG_EFFECTIVE_RATE"));
			obj.setR28_VOLUME(rs.getBigDecimal("R28_VOLUME"));
			obj.setR29_LENDING(rs.getString("R29_LENDING"));
			obj.setR29_NOMINAL_INTEREST_RATE(rs.getString("R29_NOMINAL_INTEREST_RATE"));
			obj.setR29_AVG_EFFECTIVE_RATE(rs.getString("R29_AVG_EFFECTIVE_RATE"));
			obj.setR29_VOLUME(rs.getBigDecimal("R29_VOLUME"));
			obj.setR30_LENDING(rs.getString("R30_LENDING"));
			obj.setR30_NOMINAL_INTEREST_RATE(rs.getString("R30_NOMINAL_INTEREST_RATE"));
			obj.setR30_AVG_EFFECTIVE_RATE(rs.getString("R30_AVG_EFFECTIVE_RATE"));
			obj.setR30_VOLUME(rs.getBigDecimal("R30_VOLUME"));
			obj.setR31_LENDING(rs.getString("R31_LENDING"));
			obj.setR31_NOMINAL_INTEREST_RATE(rs.getString("R31_NOMINAL_INTEREST_RATE"));
			obj.setR31_AVG_EFFECTIVE_RATE(rs.getString("R31_AVG_EFFECTIVE_RATE"));
			obj.setR31_VOLUME(rs.getBigDecimal("R31_VOLUME"));
			obj.setR32_LENDING(rs.getString("R32_LENDING"));
			obj.setR32_NOMINAL_INTEREST_RATE(rs.getString("R32_NOMINAL_INTEREST_RATE"));
			obj.setR32_AVG_EFFECTIVE_RATE(rs.getString("R32_AVG_EFFECTIVE_RATE"));
			obj.setR32_VOLUME(rs.getBigDecimal("R32_VOLUME"));
			obj.setR33_LENDING(rs.getString("R33_LENDING"));
			obj.setR33_NOMINAL_INTEREST_RATE(rs.getString("R33_NOMINAL_INTEREST_RATE"));
			obj.setR33_AVG_EFFECTIVE_RATE(rs.getString("R33_AVG_EFFECTIVE_RATE"));
			obj.setR33_VOLUME(rs.getBigDecimal("R33_VOLUME"));
			obj.setR34_LENDING(rs.getString("R34_LENDING"));
			obj.setR34_NOMINAL_INTEREST_RATE(rs.getString("R34_NOMINAL_INTEREST_RATE"));
			obj.setR34_AVG_EFFECTIVE_RATE(rs.getString("R34_AVG_EFFECTIVE_RATE"));
			obj.setR34_VOLUME(rs.getBigDecimal("R34_VOLUME"));
			obj.setR35_LENDING(rs.getString("R35_LENDING"));
			obj.setR35_NOMINAL_INTEREST_RATE(rs.getString("R35_NOMINAL_INTEREST_RATE"));
			obj.setR35_AVG_EFFECTIVE_RATE(rs.getString("R35_AVG_EFFECTIVE_RATE"));
			obj.setR35_VOLUME(rs.getBigDecimal("R35_VOLUME"));
			obj.setR36_LENDING(rs.getString("R36_LENDING"));
			obj.setR36_NOMINAL_INTEREST_RATE(rs.getString("R36_NOMINAL_INTEREST_RATE"));
			obj.setR36_AVG_EFFECTIVE_RATE(rs.getString("R36_AVG_EFFECTIVE_RATE"));
			obj.setR36_VOLUME(rs.getBigDecimal("R36_VOLUME"));
			obj.setR37_LENDING(rs.getString("R37_LENDING"));
			obj.setR37_NOMINAL_INTEREST_RATE(rs.getString("R37_NOMINAL_INTEREST_RATE"));
			obj.setR37_AVG_EFFECTIVE_RATE(rs.getString("R37_AVG_EFFECTIVE_RATE"));
			obj.setR37_VOLUME(rs.getBigDecimal("R37_VOLUME"));
			obj.setR38_LENDING(rs.getString("R38_LENDING"));
			obj.setR38_NOMINAL_INTEREST_RATE(rs.getString("R38_NOMINAL_INTEREST_RATE"));
			obj.setR38_AVG_EFFECTIVE_RATE(rs.getString("R38_AVG_EFFECTIVE_RATE"));
			obj.setR38_VOLUME(rs.getBigDecimal("R38_VOLUME"));
			obj.setR39_LENDING(rs.getString("R39_LENDING"));
			obj.setR39_NOMINAL_INTEREST_RATE(rs.getString("R39_NOMINAL_INTEREST_RATE"));
			obj.setR39_AVG_EFFECTIVE_RATE(rs.getString("R39_AVG_EFFECTIVE_RATE"));
			obj.setR39_VOLUME(rs.getBigDecimal("R39_VOLUME"));
			obj.setR40_LENDING(rs.getString("R40_LENDING"));
			obj.setR40_NOMINAL_INTEREST_RATE(rs.getString("R40_NOMINAL_INTEREST_RATE"));
			obj.setR40_AVG_EFFECTIVE_RATE(rs.getString("R40_AVG_EFFECTIVE_RATE"));
			obj.setR40_VOLUME(rs.getBigDecimal("R40_VOLUME"));
			obj.setR41_LENDING(rs.getString("R41_LENDING"));
			obj.setR41_NOMINAL_INTEREST_RATE(rs.getString("R41_NOMINAL_INTEREST_RATE"));
			obj.setR41_AVG_EFFECTIVE_RATE(rs.getString("R41_AVG_EFFECTIVE_RATE"));
			obj.setR41_VOLUME(rs.getBigDecimal("R41_VOLUME"));
			obj.setR42_LENDING(rs.getString("R42_LENDING"));
			obj.setR42_NOMINAL_INTEREST_RATE(rs.getString("R42_NOMINAL_INTEREST_RATE"));
			obj.setR42_AVG_EFFECTIVE_RATE(rs.getString("R42_AVG_EFFECTIVE_RATE"));
			obj.setR42_VOLUME(rs.getBigDecimal("R42_VOLUME"));
			return obj;
		}
	}

	class M_INT_RATESArchivalDetailRowMapper implements RowMapper<M_INT_RATES_Archival_Detail_Entity> {
		@Override
		public M_INT_RATES_Archival_Detail_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_INT_RATES_Archival_Detail_Entity obj = new M_INT_RATES_Archival_Detail_Entity();
			obj.setReport_date(rs.getDate("REPORT_DATE"));
			obj.setReport_version(rs.getBigDecimal("REPORT_VERSION"));
			obj.setReportResubDate(rs.getDate("REPORT_RESUBDATE"));
			obj.setReport_frequency(rs.getString("REPORT_FREQUENCY"));
			obj.setReport_code(rs.getString("REPORT_CODE"));
			obj.setReport_desc(rs.getString("REPORT_DESC"));
			obj.setEntity_flg(rs.getString("ENTITY_FLG"));
			obj.setModify_flg(rs.getString("MODIFY_FLG"));
			obj.setDel_flg(rs.getString("DEL_FLG"));
			obj.setR11_LENDING(rs.getString("R11_LENDING"));
			obj.setR11_NOMINAL_INTEREST_RATE(rs.getString("R11_NOMINAL_INTEREST_RATE"));
			obj.setR11_AVG_EFFECTIVE_RATE(rs.getString("R11_AVG_EFFECTIVE_RATE"));
			obj.setR11_VOLUME(rs.getBigDecimal("R11_VOLUME"));
			obj.setR12_LENDING(rs.getString("R12_LENDING"));
			obj.setR12_NOMINAL_INTEREST_RATE(rs.getString("R12_NOMINAL_INTEREST_RATE"));
			obj.setR12_AVG_EFFECTIVE_RATE(rs.getString("R12_AVG_EFFECTIVE_RATE"));
			obj.setR12_VOLUME(rs.getBigDecimal("R12_VOLUME"));
			obj.setR13_LENDING(rs.getString("R13_LENDING"));
			obj.setR13_NOMINAL_INTEREST_RATE(rs.getString("R13_NOMINAL_INTEREST_RATE"));
			obj.setR13_AVG_EFFECTIVE_RATE(rs.getString("R13_AVG_EFFECTIVE_RATE"));
			obj.setR13_VOLUME(rs.getBigDecimal("R13_VOLUME"));
			obj.setR14_LENDING(rs.getString("R14_LENDING"));
			obj.setR14_NOMINAL_INTEREST_RATE(rs.getString("R14_NOMINAL_INTEREST_RATE"));
			obj.setR14_AVG_EFFECTIVE_RATE(rs.getString("R14_AVG_EFFECTIVE_RATE"));
			obj.setR14_VOLUME(rs.getBigDecimal("R14_VOLUME"));
			obj.setR15_LENDING(rs.getString("R15_LENDING"));
			obj.setR15_NOMINAL_INTEREST_RATE(rs.getString("R15_NOMINAL_INTEREST_RATE"));
			obj.setR15_AVG_EFFECTIVE_RATE(rs.getString("R15_AVG_EFFECTIVE_RATE"));
			obj.setR15_VOLUME(rs.getBigDecimal("R15_VOLUME"));
			obj.setR16_LENDING(rs.getString("R16_LENDING"));
			obj.setR16_NOMINAL_INTEREST_RATE(rs.getString("R16_NOMINAL_INTEREST_RATE"));
			obj.setR16_AVG_EFFECTIVE_RATE(rs.getString("R16_AVG_EFFECTIVE_RATE"));
			obj.setR16_VOLUME(rs.getBigDecimal("R16_VOLUME"));
			obj.setR17_LENDING(rs.getString("R17_LENDING"));
			obj.setR17_NOMINAL_INTEREST_RATE(rs.getString("R17_NOMINAL_INTEREST_RATE"));
			obj.setR17_AVG_EFFECTIVE_RATE(rs.getString("R17_AVG_EFFECTIVE_RATE"));
			obj.setR17_VOLUME(rs.getBigDecimal("R17_VOLUME"));
			obj.setR18_LENDING(rs.getString("R18_LENDING"));
			obj.setR18_NOMINAL_INTEREST_RATE(rs.getString("R18_NOMINAL_INTEREST_RATE"));
			obj.setR18_AVG_EFFECTIVE_RATE(rs.getString("R18_AVG_EFFECTIVE_RATE"));
			obj.setR18_VOLUME(rs.getBigDecimal("R18_VOLUME"));
			obj.setR19_LENDING(rs.getString("R19_LENDING"));
			obj.setR19_NOMINAL_INTEREST_RATE(rs.getString("R19_NOMINAL_INTEREST_RATE"));
			obj.setR19_AVG_EFFECTIVE_RATE(rs.getString("R19_AVG_EFFECTIVE_RATE"));
			obj.setR19_VOLUME(rs.getBigDecimal("R19_VOLUME"));
			obj.setR20_LENDING(rs.getString("R20_LENDING"));
			obj.setR20_NOMINAL_INTEREST_RATE(rs.getString("R20_NOMINAL_INTEREST_RATE"));
			obj.setR20_AVG_EFFECTIVE_RATE(rs.getString("R20_AVG_EFFECTIVE_RATE"));
			obj.setR20_VOLUME(rs.getBigDecimal("R20_VOLUME"));
			obj.setR21_LENDING(rs.getString("R21_LENDING"));
			obj.setR21_NOMINAL_INTEREST_RATE(rs.getString("R21_NOMINAL_INTEREST_RATE"));
			obj.setR21_AVG_EFFECTIVE_RATE(rs.getString("R21_AVG_EFFECTIVE_RATE"));
			obj.setR21_VOLUME(rs.getBigDecimal("R21_VOLUME"));
			obj.setR22_LENDING(rs.getString("R22_LENDING"));
			obj.setR22_NOMINAL_INTEREST_RATE(rs.getString("R22_NOMINAL_INTEREST_RATE"));
			obj.setR22_AVG_EFFECTIVE_RATE(rs.getString("R22_AVG_EFFECTIVE_RATE"));
			obj.setR22_VOLUME(rs.getBigDecimal("R22_VOLUME"));
			obj.setR23_LENDING(rs.getString("R23_LENDING"));
			obj.setR23_NOMINAL_INTEREST_RATE(rs.getString("R23_NOMINAL_INTEREST_RATE"));
			obj.setR23_AVG_EFFECTIVE_RATE(rs.getString("R23_AVG_EFFECTIVE_RATE"));
			obj.setR23_VOLUME(rs.getBigDecimal("R23_VOLUME"));
			obj.setR24_LENDING(rs.getString("R24_LENDING"));
			obj.setR24_NOMINAL_INTEREST_RATE(rs.getString("R24_NOMINAL_INTEREST_RATE"));
			obj.setR24_AVG_EFFECTIVE_RATE(rs.getString("R24_AVG_EFFECTIVE_RATE"));
			obj.setR24_VOLUME(rs.getBigDecimal("R24_VOLUME"));
			obj.setR25_LENDING(rs.getString("R25_LENDING"));
			obj.setR25_NOMINAL_INTEREST_RATE(rs.getString("R25_NOMINAL_INTEREST_RATE"));
			obj.setR25_AVG_EFFECTIVE_RATE(rs.getString("R25_AVG_EFFECTIVE_RATE"));
			obj.setR25_VOLUME(rs.getBigDecimal("R25_VOLUME"));
			obj.setR26_LENDING(rs.getString("R26_LENDING"));
			obj.setR26_NOMINAL_INTEREST_RATE(rs.getString("R26_NOMINAL_INTEREST_RATE"));
			obj.setR26_AVG_EFFECTIVE_RATE(rs.getString("R26_AVG_EFFECTIVE_RATE"));
			obj.setR26_VOLUME(rs.getBigDecimal("R26_VOLUME"));
			obj.setR27_LENDING(rs.getString("R27_LENDING"));
			obj.setR27_NOMINAL_INTEREST_RATE(rs.getString("R27_NOMINAL_INTEREST_RATE"));
			obj.setR27_AVG_EFFECTIVE_RATE(rs.getString("R27_AVG_EFFECTIVE_RATE"));
			obj.setR27_VOLUME(rs.getBigDecimal("R27_VOLUME"));
			obj.setR28_LENDING(rs.getString("R28_LENDING"));
			obj.setR28_NOMINAL_INTEREST_RATE(rs.getString("R28_NOMINAL_INTEREST_RATE"));
			obj.setR28_AVG_EFFECTIVE_RATE(rs.getString("R28_AVG_EFFECTIVE_RATE"));
			obj.setR28_VOLUME(rs.getBigDecimal("R28_VOLUME"));
			obj.setR29_LENDING(rs.getString("R29_LENDING"));
			obj.setR29_NOMINAL_INTEREST_RATE(rs.getString("R29_NOMINAL_INTEREST_RATE"));
			obj.setR29_AVG_EFFECTIVE_RATE(rs.getString("R29_AVG_EFFECTIVE_RATE"));
			obj.setR29_VOLUME(rs.getBigDecimal("R29_VOLUME"));
			obj.setR30_LENDING(rs.getString("R30_LENDING"));
			obj.setR30_NOMINAL_INTEREST_RATE(rs.getString("R30_NOMINAL_INTEREST_RATE"));
			obj.setR30_AVG_EFFECTIVE_RATE(rs.getString("R30_AVG_EFFECTIVE_RATE"));
			obj.setR30_VOLUME(rs.getBigDecimal("R30_VOLUME"));
			obj.setR31_LENDING(rs.getString("R31_LENDING"));
			obj.setR31_NOMINAL_INTEREST_RATE(rs.getString("R31_NOMINAL_INTEREST_RATE"));
			obj.setR31_AVG_EFFECTIVE_RATE(rs.getString("R31_AVG_EFFECTIVE_RATE"));
			obj.setR31_VOLUME(rs.getBigDecimal("R31_VOLUME"));
			obj.setR32_LENDING(rs.getString("R32_LENDING"));
			obj.setR32_NOMINAL_INTEREST_RATE(rs.getString("R32_NOMINAL_INTEREST_RATE"));
			obj.setR32_AVG_EFFECTIVE_RATE(rs.getString("R32_AVG_EFFECTIVE_RATE"));
			obj.setR32_VOLUME(rs.getBigDecimal("R32_VOLUME"));
			obj.setR33_LENDING(rs.getString("R33_LENDING"));
			obj.setR33_NOMINAL_INTEREST_RATE(rs.getString("R33_NOMINAL_INTEREST_RATE"));
			obj.setR33_AVG_EFFECTIVE_RATE(rs.getString("R33_AVG_EFFECTIVE_RATE"));
			obj.setR33_VOLUME(rs.getBigDecimal("R33_VOLUME"));
			obj.setR34_LENDING(rs.getString("R34_LENDING"));
			obj.setR34_NOMINAL_INTEREST_RATE(rs.getString("R34_NOMINAL_INTEREST_RATE"));
			obj.setR34_AVG_EFFECTIVE_RATE(rs.getString("R34_AVG_EFFECTIVE_RATE"));
			obj.setR34_VOLUME(rs.getBigDecimal("R34_VOLUME"));
			obj.setR35_LENDING(rs.getString("R35_LENDING"));
			obj.setR35_NOMINAL_INTEREST_RATE(rs.getString("R35_NOMINAL_INTEREST_RATE"));
			obj.setR35_AVG_EFFECTIVE_RATE(rs.getString("R35_AVG_EFFECTIVE_RATE"));
			obj.setR35_VOLUME(rs.getBigDecimal("R35_VOLUME"));
			obj.setR36_LENDING(rs.getString("R36_LENDING"));
			obj.setR36_NOMINAL_INTEREST_RATE(rs.getString("R36_NOMINAL_INTEREST_RATE"));
			obj.setR36_AVG_EFFECTIVE_RATE(rs.getString("R36_AVG_EFFECTIVE_RATE"));
			obj.setR36_VOLUME(rs.getBigDecimal("R36_VOLUME"));
			obj.setR37_LENDING(rs.getString("R37_LENDING"));
			obj.setR37_NOMINAL_INTEREST_RATE(rs.getString("R37_NOMINAL_INTEREST_RATE"));
			obj.setR37_AVG_EFFECTIVE_RATE(rs.getString("R37_AVG_EFFECTIVE_RATE"));
			obj.setR37_VOLUME(rs.getBigDecimal("R37_VOLUME"));
			obj.setR38_LENDING(rs.getString("R38_LENDING"));
			obj.setR38_NOMINAL_INTEREST_RATE(rs.getString("R38_NOMINAL_INTEREST_RATE"));
			obj.setR38_AVG_EFFECTIVE_RATE(rs.getString("R38_AVG_EFFECTIVE_RATE"));
			obj.setR38_VOLUME(rs.getBigDecimal("R38_VOLUME"));
			obj.setR39_LENDING(rs.getString("R39_LENDING"));
			obj.setR39_NOMINAL_INTEREST_RATE(rs.getString("R39_NOMINAL_INTEREST_RATE"));
			obj.setR39_AVG_EFFECTIVE_RATE(rs.getString("R39_AVG_EFFECTIVE_RATE"));
			obj.setR39_VOLUME(rs.getBigDecimal("R39_VOLUME"));
			obj.setR40_LENDING(rs.getString("R40_LENDING"));
			obj.setR40_NOMINAL_INTEREST_RATE(rs.getString("R40_NOMINAL_INTEREST_RATE"));
			obj.setR40_AVG_EFFECTIVE_RATE(rs.getString("R40_AVG_EFFECTIVE_RATE"));
			obj.setR40_VOLUME(rs.getBigDecimal("R40_VOLUME"));
			obj.setR41_LENDING(rs.getString("R41_LENDING"));
			obj.setR41_NOMINAL_INTEREST_RATE(rs.getString("R41_NOMINAL_INTEREST_RATE"));
			obj.setR41_AVG_EFFECTIVE_RATE(rs.getString("R41_AVG_EFFECTIVE_RATE"));
			obj.setR41_VOLUME(rs.getBigDecimal("R41_VOLUME"));
			obj.setR42_LENDING(rs.getString("R42_LENDING"));
			obj.setR42_NOMINAL_INTEREST_RATE(rs.getString("R42_NOMINAL_INTEREST_RATE"));
			obj.setR42_AVG_EFFECTIVE_RATE(rs.getString("R42_AVG_EFFECTIVE_RATE"));
			obj.setR42_VOLUME(rs.getBigDecimal("R42_VOLUME"));
			return obj;
		}
	}

	class M_INT_RATESResubSummaryRowMapper implements RowMapper<M_INT_RATES_RESUB_Summary_Entity> {
		@Override
		public M_INT_RATES_RESUB_Summary_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_INT_RATES_RESUB_Summary_Entity obj = new M_INT_RATES_RESUB_Summary_Entity();
			obj.setReport_date(rs.getDate("REPORT_DATE"));
			obj.setReport_version(rs.getBigDecimal("REPORT_VERSION"));
			obj.setReportResubDate(rs.getDate("REPORT_RESUBDATE"));
			obj.setReport_frequency(rs.getString("REPORT_FREQUENCY"));
			obj.setReport_code(rs.getString("REPORT_CODE"));
			obj.setReport_desc(rs.getString("REPORT_DESC"));
			obj.setEntity_flg(rs.getString("ENTITY_FLG"));
			obj.setModify_flg(rs.getString("MODIFY_FLG"));
			obj.setDel_flg(rs.getString("DEL_FLG"));
			obj.setR11_LENDING(rs.getString("R11_LENDING"));
			obj.setR11_NOMINAL_INTEREST_RATE(rs.getString("R11_NOMINAL_INTEREST_RATE"));
			obj.setR11_AVG_EFFECTIVE_RATE(rs.getString("R11_AVG_EFFECTIVE_RATE"));
			obj.setR11_VOLUME(rs.getBigDecimal("R11_VOLUME"));
			obj.setR12_LENDING(rs.getString("R12_LENDING"));
			obj.setR12_NOMINAL_INTEREST_RATE(rs.getString("R12_NOMINAL_INTEREST_RATE"));
			obj.setR12_AVG_EFFECTIVE_RATE(rs.getString("R12_AVG_EFFECTIVE_RATE"));
			obj.setR12_VOLUME(rs.getBigDecimal("R12_VOLUME"));
			obj.setR13_LENDING(rs.getString("R13_LENDING"));
			obj.setR13_NOMINAL_INTEREST_RATE(rs.getString("R13_NOMINAL_INTEREST_RATE"));
			obj.setR13_AVG_EFFECTIVE_RATE(rs.getString("R13_AVG_EFFECTIVE_RATE"));
			obj.setR13_VOLUME(rs.getBigDecimal("R13_VOLUME"));
			obj.setR14_LENDING(rs.getString("R14_LENDING"));
			obj.setR14_NOMINAL_INTEREST_RATE(rs.getString("R14_NOMINAL_INTEREST_RATE"));
			obj.setR14_AVG_EFFECTIVE_RATE(rs.getString("R14_AVG_EFFECTIVE_RATE"));
			obj.setR14_VOLUME(rs.getBigDecimal("R14_VOLUME"));
			obj.setR15_LENDING(rs.getString("R15_LENDING"));
			obj.setR15_NOMINAL_INTEREST_RATE(rs.getString("R15_NOMINAL_INTEREST_RATE"));
			obj.setR15_AVG_EFFECTIVE_RATE(rs.getString("R15_AVG_EFFECTIVE_RATE"));
			obj.setR15_VOLUME(rs.getBigDecimal("R15_VOLUME"));
			obj.setR16_LENDING(rs.getString("R16_LENDING"));
			obj.setR16_NOMINAL_INTEREST_RATE(rs.getString("R16_NOMINAL_INTEREST_RATE"));
			obj.setR16_AVG_EFFECTIVE_RATE(rs.getString("R16_AVG_EFFECTIVE_RATE"));
			obj.setR16_VOLUME(rs.getBigDecimal("R16_VOLUME"));
			obj.setR17_LENDING(rs.getString("R17_LENDING"));
			obj.setR17_NOMINAL_INTEREST_RATE(rs.getString("R17_NOMINAL_INTEREST_RATE"));
			obj.setR17_AVG_EFFECTIVE_RATE(rs.getString("R17_AVG_EFFECTIVE_RATE"));
			obj.setR17_VOLUME(rs.getBigDecimal("R17_VOLUME"));
			obj.setR18_LENDING(rs.getString("R18_LENDING"));
			obj.setR18_NOMINAL_INTEREST_RATE(rs.getString("R18_NOMINAL_INTEREST_RATE"));
			obj.setR18_AVG_EFFECTIVE_RATE(rs.getString("R18_AVG_EFFECTIVE_RATE"));
			obj.setR18_VOLUME(rs.getBigDecimal("R18_VOLUME"));
			obj.setR19_LENDING(rs.getString("R19_LENDING"));
			obj.setR19_NOMINAL_INTEREST_RATE(rs.getString("R19_NOMINAL_INTEREST_RATE"));
			obj.setR19_AVG_EFFECTIVE_RATE(rs.getString("R19_AVG_EFFECTIVE_RATE"));
			obj.setR19_VOLUME(rs.getBigDecimal("R19_VOLUME"));
			obj.setR20_LENDING(rs.getString("R20_LENDING"));
			obj.setR20_NOMINAL_INTEREST_RATE(rs.getString("R20_NOMINAL_INTEREST_RATE"));
			obj.setR20_AVG_EFFECTIVE_RATE(rs.getString("R20_AVG_EFFECTIVE_RATE"));
			obj.setR20_VOLUME(rs.getBigDecimal("R20_VOLUME"));
			obj.setR21_LENDING(rs.getString("R21_LENDING"));
			obj.setR21_NOMINAL_INTEREST_RATE(rs.getString("R21_NOMINAL_INTEREST_RATE"));
			obj.setR21_AVG_EFFECTIVE_RATE(rs.getString("R21_AVG_EFFECTIVE_RATE"));
			obj.setR21_VOLUME(rs.getBigDecimal("R21_VOLUME"));
			obj.setR22_LENDING(rs.getString("R22_LENDING"));
			obj.setR22_NOMINAL_INTEREST_RATE(rs.getString("R22_NOMINAL_INTEREST_RATE"));
			obj.setR22_AVG_EFFECTIVE_RATE(rs.getString("R22_AVG_EFFECTIVE_RATE"));
			obj.setR22_VOLUME(rs.getBigDecimal("R22_VOLUME"));
			obj.setR23_LENDING(rs.getString("R23_LENDING"));
			obj.setR23_NOMINAL_INTEREST_RATE(rs.getString("R23_NOMINAL_INTEREST_RATE"));
			obj.setR23_AVG_EFFECTIVE_RATE(rs.getString("R23_AVG_EFFECTIVE_RATE"));
			obj.setR23_VOLUME(rs.getBigDecimal("R23_VOLUME"));
			obj.setR24_LENDING(rs.getString("R24_LENDING"));
			obj.setR24_NOMINAL_INTEREST_RATE(rs.getString("R24_NOMINAL_INTEREST_RATE"));
			obj.setR24_AVG_EFFECTIVE_RATE(rs.getString("R24_AVG_EFFECTIVE_RATE"));
			obj.setR24_VOLUME(rs.getBigDecimal("R24_VOLUME"));
			obj.setR25_LENDING(rs.getString("R25_LENDING"));
			obj.setR25_NOMINAL_INTEREST_RATE(rs.getString("R25_NOMINAL_INTEREST_RATE"));
			obj.setR25_AVG_EFFECTIVE_RATE(rs.getString("R25_AVG_EFFECTIVE_RATE"));
			obj.setR25_VOLUME(rs.getBigDecimal("R25_VOLUME"));
			obj.setR26_LENDING(rs.getString("R26_LENDING"));
			obj.setR26_NOMINAL_INTEREST_RATE(rs.getString("R26_NOMINAL_INTEREST_RATE"));
			obj.setR26_AVG_EFFECTIVE_RATE(rs.getString("R26_AVG_EFFECTIVE_RATE"));
			obj.setR26_VOLUME(rs.getBigDecimal("R26_VOLUME"));
			obj.setR27_LENDING(rs.getString("R27_LENDING"));
			obj.setR27_NOMINAL_INTEREST_RATE(rs.getString("R27_NOMINAL_INTEREST_RATE"));
			obj.setR27_AVG_EFFECTIVE_RATE(rs.getString("R27_AVG_EFFECTIVE_RATE"));
			obj.setR27_VOLUME(rs.getBigDecimal("R27_VOLUME"));
			obj.setR28_LENDING(rs.getString("R28_LENDING"));
			obj.setR28_NOMINAL_INTEREST_RATE(rs.getString("R28_NOMINAL_INTEREST_RATE"));
			obj.setR28_AVG_EFFECTIVE_RATE(rs.getString("R28_AVG_EFFECTIVE_RATE"));
			obj.setR28_VOLUME(rs.getBigDecimal("R28_VOLUME"));
			obj.setR29_LENDING(rs.getString("R29_LENDING"));
			obj.setR29_NOMINAL_INTEREST_RATE(rs.getString("R29_NOMINAL_INTEREST_RATE"));
			obj.setR29_AVG_EFFECTIVE_RATE(rs.getString("R29_AVG_EFFECTIVE_RATE"));
			obj.setR29_VOLUME(rs.getBigDecimal("R29_VOLUME"));
			obj.setR30_LENDING(rs.getString("R30_LENDING"));
			obj.setR30_NOMINAL_INTEREST_RATE(rs.getString("R30_NOMINAL_INTEREST_RATE"));
			obj.setR30_AVG_EFFECTIVE_RATE(rs.getString("R30_AVG_EFFECTIVE_RATE"));
			obj.setR30_VOLUME(rs.getBigDecimal("R30_VOLUME"));
			obj.setR31_LENDING(rs.getString("R31_LENDING"));
			obj.setR31_NOMINAL_INTEREST_RATE(rs.getString("R31_NOMINAL_INTEREST_RATE"));
			obj.setR31_AVG_EFFECTIVE_RATE(rs.getString("R31_AVG_EFFECTIVE_RATE"));
			obj.setR31_VOLUME(rs.getBigDecimal("R31_VOLUME"));
			obj.setR32_LENDING(rs.getString("R32_LENDING"));
			obj.setR32_NOMINAL_INTEREST_RATE(rs.getString("R32_NOMINAL_INTEREST_RATE"));
			obj.setR32_AVG_EFFECTIVE_RATE(rs.getString("R32_AVG_EFFECTIVE_RATE"));
			obj.setR32_VOLUME(rs.getBigDecimal("R32_VOLUME"));
			obj.setR33_LENDING(rs.getString("R33_LENDING"));
			obj.setR33_NOMINAL_INTEREST_RATE(rs.getString("R33_NOMINAL_INTEREST_RATE"));
			obj.setR33_AVG_EFFECTIVE_RATE(rs.getString("R33_AVG_EFFECTIVE_RATE"));
			obj.setR33_VOLUME(rs.getBigDecimal("R33_VOLUME"));
			obj.setR34_LENDING(rs.getString("R34_LENDING"));
			obj.setR34_NOMINAL_INTEREST_RATE(rs.getString("R34_NOMINAL_INTEREST_RATE"));
			obj.setR34_AVG_EFFECTIVE_RATE(rs.getString("R34_AVG_EFFECTIVE_RATE"));
			obj.setR34_VOLUME(rs.getBigDecimal("R34_VOLUME"));
			obj.setR35_LENDING(rs.getString("R35_LENDING"));
			obj.setR35_NOMINAL_INTEREST_RATE(rs.getString("R35_NOMINAL_INTEREST_RATE"));
			obj.setR35_AVG_EFFECTIVE_RATE(rs.getString("R35_AVG_EFFECTIVE_RATE"));
			obj.setR35_VOLUME(rs.getBigDecimal("R35_VOLUME"));
			obj.setR36_LENDING(rs.getString("R36_LENDING"));
			obj.setR36_NOMINAL_INTEREST_RATE(rs.getString("R36_NOMINAL_INTEREST_RATE"));
			obj.setR36_AVG_EFFECTIVE_RATE(rs.getString("R36_AVG_EFFECTIVE_RATE"));
			obj.setR36_VOLUME(rs.getBigDecimal("R36_VOLUME"));
			obj.setR37_LENDING(rs.getString("R37_LENDING"));
			obj.setR37_NOMINAL_INTEREST_RATE(rs.getString("R37_NOMINAL_INTEREST_RATE"));
			obj.setR37_AVG_EFFECTIVE_RATE(rs.getString("R37_AVG_EFFECTIVE_RATE"));
			obj.setR37_VOLUME(rs.getBigDecimal("R37_VOLUME"));
			obj.setR38_LENDING(rs.getString("R38_LENDING"));
			obj.setR38_NOMINAL_INTEREST_RATE(rs.getString("R38_NOMINAL_INTEREST_RATE"));
			obj.setR38_AVG_EFFECTIVE_RATE(rs.getString("R38_AVG_EFFECTIVE_RATE"));
			obj.setR38_VOLUME(rs.getBigDecimal("R38_VOLUME"));
			obj.setR39_LENDING(rs.getString("R39_LENDING"));
			obj.setR39_NOMINAL_INTEREST_RATE(rs.getString("R39_NOMINAL_INTEREST_RATE"));
			obj.setR39_AVG_EFFECTIVE_RATE(rs.getString("R39_AVG_EFFECTIVE_RATE"));
			obj.setR39_VOLUME(rs.getBigDecimal("R39_VOLUME"));
			obj.setR40_LENDING(rs.getString("R40_LENDING"));
			obj.setR40_NOMINAL_INTEREST_RATE(rs.getString("R40_NOMINAL_INTEREST_RATE"));
			obj.setR40_AVG_EFFECTIVE_RATE(rs.getString("R40_AVG_EFFECTIVE_RATE"));
			obj.setR40_VOLUME(rs.getBigDecimal("R40_VOLUME"));
			obj.setR41_LENDING(rs.getString("R41_LENDING"));
			obj.setR41_NOMINAL_INTEREST_RATE(rs.getString("R41_NOMINAL_INTEREST_RATE"));
			obj.setR41_AVG_EFFECTIVE_RATE(rs.getString("R41_AVG_EFFECTIVE_RATE"));
			obj.setR41_VOLUME(rs.getBigDecimal("R41_VOLUME"));
			obj.setR42_LENDING(rs.getString("R42_LENDING"));
			obj.setR42_NOMINAL_INTEREST_RATE(rs.getString("R42_NOMINAL_INTEREST_RATE"));
			obj.setR42_AVG_EFFECTIVE_RATE(rs.getString("R42_AVG_EFFECTIVE_RATE"));
			obj.setR42_VOLUME(rs.getBigDecimal("R42_VOLUME"));
			return obj;
		}
	}

	class M_INT_RATESResubDetailRowMapper implements RowMapper<M_INT_RATES_RESUB_Detail_Entity> {
		@Override
		public M_INT_RATES_RESUB_Detail_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_INT_RATES_RESUB_Detail_Entity obj = new M_INT_RATES_RESUB_Detail_Entity();
			obj.setReport_date(rs.getDate("REPORT_DATE"));
			obj.setReport_version(rs.getBigDecimal("REPORT_VERSION"));
			obj.setReportResubDate(rs.getDate("REPORT_RESUBDATE"));
			obj.setReport_frequency(rs.getString("REPORT_FREQUENCY"));
			obj.setReport_code(rs.getString("REPORT_CODE"));
			obj.setReport_desc(rs.getString("REPORT_DESC"));
			obj.setEntity_flg(rs.getString("ENTITY_FLG"));
			obj.setModify_flg(rs.getString("MODIFY_FLG"));
			obj.setDel_flg(rs.getString("DEL_FLG"));
			obj.setR11_LENDING(rs.getString("R11_LENDING"));
			obj.setR11_NOMINAL_INTEREST_RATE(rs.getString("R11_NOMINAL_INTEREST_RATE"));
			obj.setR11_AVG_EFFECTIVE_RATE(rs.getString("R11_AVG_EFFECTIVE_RATE"));
			obj.setR11_VOLUME(rs.getBigDecimal("R11_VOLUME"));
			obj.setR12_LENDING(rs.getString("R12_LENDING"));
			obj.setR12_NOMINAL_INTEREST_RATE(rs.getString("R12_NOMINAL_INTEREST_RATE"));
			obj.setR12_AVG_EFFECTIVE_RATE(rs.getString("R12_AVG_EFFECTIVE_RATE"));
			obj.setR12_VOLUME(rs.getBigDecimal("R12_VOLUME"));
			obj.setR13_LENDING(rs.getString("R13_LENDING"));
			obj.setR13_NOMINAL_INTEREST_RATE(rs.getString("R13_NOMINAL_INTEREST_RATE"));
			obj.setR13_AVG_EFFECTIVE_RATE(rs.getString("R13_AVG_EFFECTIVE_RATE"));
			obj.setR13_VOLUME(rs.getBigDecimal("R13_VOLUME"));
			obj.setR14_LENDING(rs.getString("R14_LENDING"));
			obj.setR14_NOMINAL_INTEREST_RATE(rs.getString("R14_NOMINAL_INTEREST_RATE"));
			obj.setR14_AVG_EFFECTIVE_RATE(rs.getString("R14_AVG_EFFECTIVE_RATE"));
			obj.setR14_VOLUME(rs.getBigDecimal("R14_VOLUME"));
			obj.setR15_LENDING(rs.getString("R15_LENDING"));
			obj.setR15_NOMINAL_INTEREST_RATE(rs.getString("R15_NOMINAL_INTEREST_RATE"));
			obj.setR15_AVG_EFFECTIVE_RATE(rs.getString("R15_AVG_EFFECTIVE_RATE"));
			obj.setR15_VOLUME(rs.getBigDecimal("R15_VOLUME"));
			obj.setR16_LENDING(rs.getString("R16_LENDING"));
			obj.setR16_NOMINAL_INTEREST_RATE(rs.getString("R16_NOMINAL_INTEREST_RATE"));
			obj.setR16_AVG_EFFECTIVE_RATE(rs.getString("R16_AVG_EFFECTIVE_RATE"));
			obj.setR16_VOLUME(rs.getBigDecimal("R16_VOLUME"));
			obj.setR17_LENDING(rs.getString("R17_LENDING"));
			obj.setR17_NOMINAL_INTEREST_RATE(rs.getString("R17_NOMINAL_INTEREST_RATE"));
			obj.setR17_AVG_EFFECTIVE_RATE(rs.getString("R17_AVG_EFFECTIVE_RATE"));
			obj.setR17_VOLUME(rs.getBigDecimal("R17_VOLUME"));
			obj.setR18_LENDING(rs.getString("R18_LENDING"));
			obj.setR18_NOMINAL_INTEREST_RATE(rs.getString("R18_NOMINAL_INTEREST_RATE"));
			obj.setR18_AVG_EFFECTIVE_RATE(rs.getString("R18_AVG_EFFECTIVE_RATE"));
			obj.setR18_VOLUME(rs.getBigDecimal("R18_VOLUME"));
			obj.setR19_LENDING(rs.getString("R19_LENDING"));
			obj.setR19_NOMINAL_INTEREST_RATE(rs.getString("R19_NOMINAL_INTEREST_RATE"));
			obj.setR19_AVG_EFFECTIVE_RATE(rs.getString("R19_AVG_EFFECTIVE_RATE"));
			obj.setR19_VOLUME(rs.getBigDecimal("R19_VOLUME"));
			obj.setR20_LENDING(rs.getString("R20_LENDING"));
			obj.setR20_NOMINAL_INTEREST_RATE(rs.getString("R20_NOMINAL_INTEREST_RATE"));
			obj.setR20_AVG_EFFECTIVE_RATE(rs.getString("R20_AVG_EFFECTIVE_RATE"));
			obj.setR20_VOLUME(rs.getBigDecimal("R20_VOLUME"));
			obj.setR21_LENDING(rs.getString("R21_LENDING"));
			obj.setR21_NOMINAL_INTEREST_RATE(rs.getString("R21_NOMINAL_INTEREST_RATE"));
			obj.setR21_AVG_EFFECTIVE_RATE(rs.getString("R21_AVG_EFFECTIVE_RATE"));
			obj.setR21_VOLUME(rs.getBigDecimal("R21_VOLUME"));
			obj.setR22_LENDING(rs.getString("R22_LENDING"));
			obj.setR22_NOMINAL_INTEREST_RATE(rs.getString("R22_NOMINAL_INTEREST_RATE"));
			obj.setR22_AVG_EFFECTIVE_RATE(rs.getString("R22_AVG_EFFECTIVE_RATE"));
			obj.setR22_VOLUME(rs.getBigDecimal("R22_VOLUME"));
			obj.setR23_LENDING(rs.getString("R23_LENDING"));
			obj.setR23_NOMINAL_INTEREST_RATE(rs.getString("R23_NOMINAL_INTEREST_RATE"));
			obj.setR23_AVG_EFFECTIVE_RATE(rs.getString("R23_AVG_EFFECTIVE_RATE"));
			obj.setR23_VOLUME(rs.getBigDecimal("R23_VOLUME"));
			obj.setR24_LENDING(rs.getString("R24_LENDING"));
			obj.setR24_NOMINAL_INTEREST_RATE(rs.getString("R24_NOMINAL_INTEREST_RATE"));
			obj.setR24_AVG_EFFECTIVE_RATE(rs.getString("R24_AVG_EFFECTIVE_RATE"));
			obj.setR24_VOLUME(rs.getBigDecimal("R24_VOLUME"));
			obj.setR25_LENDING(rs.getString("R25_LENDING"));
			obj.setR25_NOMINAL_INTEREST_RATE(rs.getString("R25_NOMINAL_INTEREST_RATE"));
			obj.setR25_AVG_EFFECTIVE_RATE(rs.getString("R25_AVG_EFFECTIVE_RATE"));
			obj.setR25_VOLUME(rs.getBigDecimal("R25_VOLUME"));
			obj.setR26_LENDING(rs.getString("R26_LENDING"));
			obj.setR26_NOMINAL_INTEREST_RATE(rs.getString("R26_NOMINAL_INTEREST_RATE"));
			obj.setR26_AVG_EFFECTIVE_RATE(rs.getString("R26_AVG_EFFECTIVE_RATE"));
			obj.setR26_VOLUME(rs.getBigDecimal("R26_VOLUME"));
			obj.setR27_LENDING(rs.getString("R27_LENDING"));
			obj.setR27_NOMINAL_INTEREST_RATE(rs.getString("R27_NOMINAL_INTEREST_RATE"));
			obj.setR27_AVG_EFFECTIVE_RATE(rs.getString("R27_AVG_EFFECTIVE_RATE"));
			obj.setR27_VOLUME(rs.getBigDecimal("R27_VOLUME"));
			obj.setR28_LENDING(rs.getString("R28_LENDING"));
			obj.setR28_NOMINAL_INTEREST_RATE(rs.getString("R28_NOMINAL_INTEREST_RATE"));
			obj.setR28_AVG_EFFECTIVE_RATE(rs.getString("R28_AVG_EFFECTIVE_RATE"));
			obj.setR28_VOLUME(rs.getBigDecimal("R28_VOLUME"));
			obj.setR29_LENDING(rs.getString("R29_LENDING"));
			obj.setR29_NOMINAL_INTEREST_RATE(rs.getString("R29_NOMINAL_INTEREST_RATE"));
			obj.setR29_AVG_EFFECTIVE_RATE(rs.getString("R29_AVG_EFFECTIVE_RATE"));
			obj.setR29_VOLUME(rs.getBigDecimal("R29_VOLUME"));
			obj.setR30_LENDING(rs.getString("R30_LENDING"));
			obj.setR30_NOMINAL_INTEREST_RATE(rs.getString("R30_NOMINAL_INTEREST_RATE"));
			obj.setR30_AVG_EFFECTIVE_RATE(rs.getString("R30_AVG_EFFECTIVE_RATE"));
			obj.setR30_VOLUME(rs.getBigDecimal("R30_VOLUME"));
			obj.setR31_LENDING(rs.getString("R31_LENDING"));
			obj.setR31_NOMINAL_INTEREST_RATE(rs.getString("R31_NOMINAL_INTEREST_RATE"));
			obj.setR31_AVG_EFFECTIVE_RATE(rs.getString("R31_AVG_EFFECTIVE_RATE"));
			obj.setR31_VOLUME(rs.getBigDecimal("R31_VOLUME"));
			obj.setR32_LENDING(rs.getString("R32_LENDING"));
			obj.setR32_NOMINAL_INTEREST_RATE(rs.getString("R32_NOMINAL_INTEREST_RATE"));
			obj.setR32_AVG_EFFECTIVE_RATE(rs.getString("R32_AVG_EFFECTIVE_RATE"));
			obj.setR32_VOLUME(rs.getBigDecimal("R32_VOLUME"));
			obj.setR33_LENDING(rs.getString("R33_LENDING"));
			obj.setR33_NOMINAL_INTEREST_RATE(rs.getString("R33_NOMINAL_INTEREST_RATE"));
			obj.setR33_AVG_EFFECTIVE_RATE(rs.getString("R33_AVG_EFFECTIVE_RATE"));
			obj.setR33_VOLUME(rs.getBigDecimal("R33_VOLUME"));
			obj.setR34_LENDING(rs.getString("R34_LENDING"));
			obj.setR34_NOMINAL_INTEREST_RATE(rs.getString("R34_NOMINAL_INTEREST_RATE"));
			obj.setR34_AVG_EFFECTIVE_RATE(rs.getString("R34_AVG_EFFECTIVE_RATE"));
			obj.setR34_VOLUME(rs.getBigDecimal("R34_VOLUME"));
			obj.setR35_LENDING(rs.getString("R35_LENDING"));
			obj.setR35_NOMINAL_INTEREST_RATE(rs.getString("R35_NOMINAL_INTEREST_RATE"));
			obj.setR35_AVG_EFFECTIVE_RATE(rs.getString("R35_AVG_EFFECTIVE_RATE"));
			obj.setR35_VOLUME(rs.getBigDecimal("R35_VOLUME"));
			obj.setR36_LENDING(rs.getString("R36_LENDING"));
			obj.setR36_NOMINAL_INTEREST_RATE(rs.getString("R36_NOMINAL_INTEREST_RATE"));
			obj.setR36_AVG_EFFECTIVE_RATE(rs.getString("R36_AVG_EFFECTIVE_RATE"));
			obj.setR36_VOLUME(rs.getBigDecimal("R36_VOLUME"));
			obj.setR37_LENDING(rs.getString("R37_LENDING"));
			obj.setR37_NOMINAL_INTEREST_RATE(rs.getString("R37_NOMINAL_INTEREST_RATE"));
			obj.setR37_AVG_EFFECTIVE_RATE(rs.getString("R37_AVG_EFFECTIVE_RATE"));
			obj.setR37_VOLUME(rs.getBigDecimal("R37_VOLUME"));
			obj.setR38_LENDING(rs.getString("R38_LENDING"));
			obj.setR38_NOMINAL_INTEREST_RATE(rs.getString("R38_NOMINAL_INTEREST_RATE"));
			obj.setR38_AVG_EFFECTIVE_RATE(rs.getString("R38_AVG_EFFECTIVE_RATE"));
			obj.setR38_VOLUME(rs.getBigDecimal("R38_VOLUME"));
			obj.setR39_LENDING(rs.getString("R39_LENDING"));
			obj.setR39_NOMINAL_INTEREST_RATE(rs.getString("R39_NOMINAL_INTEREST_RATE"));
			obj.setR39_AVG_EFFECTIVE_RATE(rs.getString("R39_AVG_EFFECTIVE_RATE"));
			obj.setR39_VOLUME(rs.getBigDecimal("R39_VOLUME"));
			obj.setR40_LENDING(rs.getString("R40_LENDING"));
			obj.setR40_NOMINAL_INTEREST_RATE(rs.getString("R40_NOMINAL_INTEREST_RATE"));
			obj.setR40_AVG_EFFECTIVE_RATE(rs.getString("R40_AVG_EFFECTIVE_RATE"));
			obj.setR40_VOLUME(rs.getBigDecimal("R40_VOLUME"));
			obj.setR41_LENDING(rs.getString("R41_LENDING"));
			obj.setR41_NOMINAL_INTEREST_RATE(rs.getString("R41_NOMINAL_INTEREST_RATE"));
			obj.setR41_AVG_EFFECTIVE_RATE(rs.getString("R41_AVG_EFFECTIVE_RATE"));
			obj.setR41_VOLUME(rs.getBigDecimal("R41_VOLUME"));
			obj.setR42_LENDING(rs.getString("R42_LENDING"));
			obj.setR42_NOMINAL_INTEREST_RATE(rs.getString("R42_NOMINAL_INTEREST_RATE"));
			obj.setR42_AVG_EFFECTIVE_RATE(rs.getString("R42_AVG_EFFECTIVE_RATE"));
			obj.setR42_VOLUME(rs.getBigDecimal("R42_VOLUME"));
			return obj;
		}
	}

}