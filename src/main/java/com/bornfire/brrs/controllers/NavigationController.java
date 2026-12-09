package com.bornfire.brrs.controllers;

import java.io.ByteArrayOutputStream;
import java.sql.CallableStatement;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.math.BigDecimal;


import javax.servlet.http.HttpServletRequest;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;

import com.bornfire.brrs.entities.AccessAndRoles;
import com.bornfire.brrs.entities.AccessandRolesRepository;
import com.bornfire.brrs.entities.BDGF_Rep;
import com.bornfire.brrs.entities.BFDB_Rep;
import com.bornfire.brrs.entities.BLBF_Rep;
import com.bornfire.brrs.entities.BRRSValidations;
import com.bornfire.brrs.entities.BRRSValidationsRepo;
import com.bornfire.brrs.entities.BRRS_Report_Mast_Rep;
import com.bornfire.brrs.entities.BankBranchMaster;
import com.bornfire.brrs.entities.BankBranchMasterRepo;
import com.bornfire.brrs.entities.BrrsCommonMappingEntity;
import com.bornfire.brrs.entities.BrrsCommonMappingRepo;
import com.bornfire.brrs.entities.BrrsMcblAccountTrackRepo;
import com.bornfire.brrs.entities.GeneralMasterEntity;
import com.bornfire.brrs.entities.GeneralMasterRepo;
import com.bornfire.brrs.entities.MCBL_Entity;
import com.bornfire.brrs.entities.MCBL_Main_Entity;
import com.bornfire.brrs.entities.MCBL_Main_Rep;
import com.bornfire.brrs.entities.MCBL_Rep;
import com.bornfire.brrs.entities.RRReport;
import com.bornfire.brrs.entities.RRReportRepo;
import com.bornfire.brrs.entities.UserProfile;
import com.bornfire.brrs.entities.UserProfileRep;
import com.bornfire.brrs.entities.ValidationResponse;
import com.bornfire.brrs.services.AccessAndRolesServices;
import com.bornfire.brrs.services.BDGF_Services;
import com.bornfire.brrs.services.BFDB_Services;
import com.bornfire.brrs.services.BLBF_Services;
import com.bornfire.brrs.services.BRRS_CRB_ReportService;
import com.bornfire.brrs.services.BRRS_SLS_INPUT_SHT_ReportService;
import com.bornfire.brrs.services.BRRS_Validation_Services;
import com.bornfire.brrs.services.BankBranchService;
import com.bornfire.brrs.services.CommonMappingService;
import com.bornfire.brrs.services.LoginServices;
import com.bornfire.brrs.services.MCBL_Services;
import com.bornfire.brrs.services.RegulatoryReportServices;
import com.bornfire.brrs.services.ReportServices;



@Controller
@ConfigurationProperties("default")
public class NavigationController {

	private static final Logger logger = LoggerFactory.getLogger(NavigationController.class);
	/*
	 * @PersistenceContext private EntityManager entityManager;
	 */
	@Autowired
	BRRS_Report_Mast_Rep BRRS_Report_Mast_Reps;
	@Autowired
	MCBL_Main_Rep MCBL_Main_Reps;
	@Autowired
	UserProfileRep UserProfileReps;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	BrrsMcblAccountTrackRepo accountTrackRepo;

	@Autowired
	BDGF_Services BDGF_Servicess;

	@Autowired
	private CommonMappingService commonMappingService;

	@Autowired
	BDGF_Rep bdgfRep;

	@Autowired
	BFDB_Rep bfdbRep;

	@Autowired
	BLBF_Rep blbfRep;

	@Autowired
	private BrrsCommonMappingRepo commonMappingRepo;

	@Autowired
	BFDB_Services BFDB_Servicess;

	@Autowired
	GeneralMasterRepo GeneralMasterRepos;
	@Autowired
	MCBL_Rep mcblRep;

	@Autowired
	ReportServices reportServices;

	@Autowired
	RegulatoryReportServices regulatoryreportservices;

	@Autowired
	BRRSValidationsRepo brrsvalidationsRepo;

	@Autowired
	RRReportRepo rrReportlist;

	@Autowired
	LoginServices loginServices;
	@Autowired
	SessionFactory sessionFactory;

	@Autowired
	AccessAndRolesServices AccessRoleService;

	@Autowired
	AccessandRolesRepository accessandrolesrepository;

	@Autowired
	BankBranchMasterRepo bankBranchMasterRepo;

	@Autowired
	private BankBranchService bankBranchService;

	@Autowired
	BrrsCommonMappingRepo CommonMappingRepo;
	
	
	@Autowired
	BRRS_CRB_ReportService brrs_crb_reportservice;

	@Autowired
	BRRS_Validation_Services BRRSValidationServices;

	private String pagesize;

	public String getPagesize() {
		return pagesize;
	}

	public void setPagesize(String pagesize) {
		this.pagesize = pagesize;
	}

	@RequestMapping(value = "Dashboard", method = { RequestMethod.GET, RequestMethod.POST })
	public String dashboard(Model md, HttpServletRequest req) {

		String userid = (String) req.getSession().getAttribute("USERID");

		md.addAttribute("changepassword", loginServices.checkPasswordChangeReq(userid));
		md.addAttribute("checkpassExpiry", loginServices.checkpassexpirty(userid));
		md.addAttribute("checkAcctExpiry", loginServices.checkAcctexpirty(userid));

		// already formatted string
		md.addAttribute("LastUploadedDate", GeneralMasterRepos.findLastUploadedReportDate());

		md.addAttribute("completed", 0);
		md.addAttribute("uncompleted", 0);
		md.addAttribute("menu", "Dashboard");

		return "Dashboard";
	}

	@RequestMapping(value = "TriggerProcedure", method = RequestMethod.POST)
	@ResponseBody
	public String callSummaryProcedure(@RequestParam("reportDate") String reportDate) {

		System.out.println("came to Procedure calling : " + reportDate);

		String sql = "{ call BRRS_COMMON_PROCEDURE(?) }";

		jdbcTemplate.update(connection -> {
			CallableStatement cs = connection.prepareCall(sql);
			cs.setString(1, reportDate); // already DD-MM-YYYY
			return cs;
		});

		return "Reports Generated for " + reportDate + " Successfully.";

	}
	
	@RequestMapping(value = "TriggerRbrCommonProcedure", method = RequestMethod.POST)
	@ResponseBody
	public String callRbrCommonProcedure(@RequestParam("reportDate") String reportDate) {

		System.out.println("came to RBR Common Procedure calling : " + reportDate);

		String sql = "{ call BRRS_RBR_COMMON_PROCEDURE(?) }";

		jdbcTemplate.update(connection -> {
			CallableStatement cs = connection.prepareCall(sql);
			cs.setString(1, reportDate); // already DD-MM-YYYY
			return cs;
		});

		return "RBR Common Procedure executed for " + reportDate + " Successfully.";
	}

	@RequestMapping(value = "AccessandRoles", method = { RequestMethod.GET, RequestMethod.POST })
	public String IPSAccessandRoles(@RequestParam(required = false) String formmode,
			@RequestParam(required = false) String userid, @RequestParam(required = false) Optional<Integer> page,
			@RequestParam(value = "size", required = false) Optional<Integer> size, Model md, HttpServletRequest req) {

		String roleId = (String) req.getSession().getAttribute("ROLEID");
		// System.out.println("role id is : " + roleId);
		md.addAttribute("IPSRoleMenu", AccessRoleService.getRoleMenu(roleId));

		if (formmode == null || formmode.equals("list")) {
			md.addAttribute("menu", "ACCESS AND ROLES");
			md.addAttribute("menuname", "ACCESS AND ROLES");
			md.addAttribute("formmode", "list");
			md.addAttribute("AccessandRoles", accessandrolesrepository.rulelist());
		} else if (formmode.equals("add")) {
			md.addAttribute("menuname", "ACCESS AND ROLES - ADD");
			md.addAttribute("formmode", "add");
		} else if (formmode.equals("edit")) {
			md.addAttribute("menuname", "ACCESS AND ROLES - EDIT");
			md.addAttribute("formmode", formmode);
			md.addAttribute("IPSAccessRole", AccessRoleService.getRoleId(userid));
		} else if (formmode.equals("view")) {
			md.addAttribute("menuname", "ACCESS AND ROLES - INQUIRY");
			md.addAttribute("formmode", formmode);
			md.addAttribute("IPSAccessRole", AccessRoleService.getRoleId(userid));

		} else if (formmode.equals("verify")) {
			md.addAttribute("menuname", "ACCESS AND ROLES - VERIFY");
			md.addAttribute("formmode", formmode);
			md.addAttribute("IPSAccessRole", AccessRoleService.getRoleId(userid));

		} else if (formmode.equals("delete")) {
			md.addAttribute("menuname", "ACCESS AND ROLES - DELETE");
			md.addAttribute("formmode", formmode);
			md.addAttribute("IPSAccessRole", AccessRoleService.getRoleId(userid));
		}

		md.addAttribute("adminflag", "adminflag");
		md.addAttribute("userprofileflag", "userprofileflag");

		return "AccessandRoles";
	}

	@RequestMapping(value = "createAccessRole", method = RequestMethod.POST)
	@ResponseBody
	public String createAccessRoleEn(@RequestParam("formmode") String formmode,
			@RequestParam(value = "adminValue", required = false) String adminValue,
			@RequestParam(value = "BRRS_ReportsValue", required = false) String BRRS_ReportsValue,
			@RequestParam(value = "Archival", required = false) String Archival,
			@RequestParam(value = "auditUsValue", required = false) String auditUsValue,
			@RequestParam(value = "finalString", required = false) String finalString,
			@ModelAttribute AccessAndRoles alertparam, Model md, HttpServletRequest rq) {

		String userid = (String) rq.getSession().getAttribute("USERID");
		String roleId = (String) rq.getSession().getAttribute("ROLEID");
		md.addAttribute("IPSRoleMenu", AccessRoleService.getRoleMenu(roleId));

		String msg = AccessRoleService.addPARAMETER(alertparam, formmode, adminValue, BRRS_ReportsValue, Archival,
				auditUsValue, finalString, userid);

		return msg;
	}

	@GetMapping("/checkRoleExists")
	@ResponseBody
	public String checkRoleExists(@RequestParam("roleId") String roleId) {
		boolean exists = accessandrolesrepository.findById(roleId).isPresent();
		return exists ? "exists" : "not_exists";
	}

	@RequestMapping(value = "UserProfile", method = { RequestMethod.GET, RequestMethod.POST })
	public String userprofile(@RequestParam(required = false) String formmode,
			@RequestParam(required = false) String userid,
			@RequestParam(value = "page", required = false) Optional<Integer> page,
			@RequestParam(value = "size", required = false) Optional<Integer> size, Model md, HttpServletRequest req) {

		int currentPage = page.orElse(0);
		int pageSize = size.orElse(Integer.parseInt(pagesize));

		String loginuserid = (String) req.getSession().getAttribute("USERID");
		String WORKCLASSAC = (String) req.getSession().getAttribute("WORKCLASS");
		String ROLEIDAC = (String) req.getSession().getAttribute("ROLEID");
		md.addAttribute("RuleIDType", accessandrolesrepository.roleidtype());
		System.out.println("loginuserid" + loginuserid);
		md.addAttribute("loginuserid", loginuserid);

		System.out.println("work class is : " + WORKCLASSAC);
		// Logging Navigation
//		loginServices.SessionLogging("USERPROFILE", "M2", req.getSession().getId(), loginuserid, req.getRemoteAddr(),
//				"ACTIVE");
		// Session hs1 = sessionFactory.getCurrentSession();
		md.addAttribute("menu", "USER PROFILE"); // To highlight the menu

		if (formmode == null || formmode.equals("list")) {

			md.addAttribute("formmode", "list");// to set which form - valid values are "edit" , "add" & "list"
			md.addAttribute("WORKCLASSAC", WORKCLASSAC);
			md.addAttribute("ROLEIDAC", ROLEIDAC);
			md.addAttribute("loginuserid", loginuserid);

			Iterable<UserProfile> user = loginServices.getUsersList();

			md.addAttribute("userProfiles", user);

		} else if (formmode.equals("edit")) {

			md.addAttribute("formmode", formmode);
			md.addAttribute("userProfile", loginServices.getUser(userid));

		} else if (formmode.equals("view")) {

			md.addAttribute("formmode", formmode);
			md.addAttribute("userProfile", loginServices.getUser(userid));

		} else if (formmode.equals("delete")) {

			md.addAttribute("formmode", formmode);
			md.addAttribute("userProfile", loginServices.getUser(userid));

		} else if (formmode.equals("add")) {
			md.addAttribute("formmode", formmode);
			md.addAttribute("userProfile", loginServices.getUser(""));
		} else if (formmode.equals("verify")) {
			md.addAttribute("WORKCLASSAC", WORKCLASSAC);
			md.addAttribute("ROLEIDAC", ROLEIDAC);
			md.addAttribute("formmode", formmode);
			md.addAttribute("userProfile", loginServices.getUser(userid));

		} else {

			md.addAttribute("formmode", formmode);
			md.addAttribute("FinUserProfiles", loginServices.getFinUsersList());
			md.addAttribute("userProfile", loginServices.getUser(""));

		}

		return "Userprofile";
	}

	@GetMapping("/getRoleDetails")
	@ResponseBody
	public AccessAndRoles getRoleDetails(@RequestParam String roleId) {
		System.out.println("role id for fetching is : " + roleId);
		return accessandrolesrepository.findById(roleId).orElse(null);
	}

	@RequestMapping(value = "createUser", method = RequestMethod.POST)
	@ResponseBody
	public String createUser(@RequestParam("formmode") String formmode, @ModelAttribute UserProfile userprofile,
			Model md, HttpServletRequest rq) {

		String mob = (String) rq.getSession().getAttribute("MOBILENUMBER");
		String role = (String) rq.getSession().getAttribute("ROLEDESC");
		String userId = (String) rq.getSession().getAttribute("USERID");
		String userName = (String) rq.getSession().getAttribute("USERNAME");
		System.out.println("came to navigation controller ");
		String msg = loginServices.addUser(userprofile, formmode, userId, userName, mob, role);

		return msg;
	}

	@RequestMapping(value = "deleteuser", method = RequestMethod.POST)
	@ResponseBody
	public String deleteuser(@RequestParam("formmode") String userid, Model md, HttpServletRequest rq) {
		System.out.println("came to Delete user nav controller");
		String msg = loginServices.deleteuser(userid);

		return msg;

	}

	@RequestMapping(value = "verifyUser", method = RequestMethod.POST)
	@ResponseBody
	public String verifyUser(@ModelAttribute UserProfile userprofile, Model md, HttpServletRequest rq) {
		String userid = (String) rq.getSession().getAttribute("USERID");
		String msg = loginServices.verifyUser(userprofile, userid);

		return msg;

	}

	@RequestMapping(value = "BRRSValidations", method = { RequestMethod.GET, RequestMethod.POST })
	public String BRRSValidations(Model md, @RequestParam(value = "rptcode", required = false) String rptcode,
			@RequestParam(value = "todate", required = false) String todate, HttpServletRequest req) {
		String roleId = (String) req.getSession().getAttribute("ROLEID");

		// md.addAttribute("reportvalue", "RBS Reports");
		// md.addAttribute("reportid", "RBSReports");

		String domainid = (String) req.getSession().getAttribute("DOMAINID");
		// md.addAttribute("reportsflag", "reportsflag");
		// md.addAttribute("menu", "RBS Data Maintenance");

		md.addAttribute("reportlist", brrsvalidationsRepo.getValidationList(rptcode));
		md.addAttribute("reportlist1", rrReportlist.getReportbyrptcode(rptcode));
		md.addAttribute("RoleId", roleId);

		md.addAttribute("rpt_date", todate);

		// md.addAttribute("rpt_date", todate);
		return "BRRS/BRRSValidations";
	}

	@RequestMapping(value = "BRRSValidationsChk", method = RequestMethod.POST)
	@ResponseBody
	public ValidationResponse brfValidationsChk(@RequestParam("srl_no") String srl_no,
			@RequestParam("rpt_code") String rpt_code, @RequestParam("report_date") String report_date,
			@ModelAttribute BRRSValidations brfValidations, Model md, HttpServletRequest rq) throws ParseException {
		logger.info("rbsValidationsChk:  Controller");
		ValidationResponse msg = BRRSValidationServices.chkBRFValidations(brfValidations, srl_no, report_date);
		md.addAttribute("reportsflag", "reportsflag");

		return msg;

	}

	@GetMapping("/checkDomainFlag")
	@ResponseBody
	public ResponseEntity<String> checkDomainFlag(@RequestParam String rptcode) {
		Optional<RRReport> report = rrReportlist.getParticularReport3(rptcode);

		if (report.isPresent()) {
			String domain = report.get().getDomain(); // Add getter in entity if not already
			if ("Y".equalsIgnoreCase(domain)) {
				return ResponseEntity.ok("ENABLED");
			} else {
				return ResponseEntity.ok("DISABLED");
			}
		} else {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("NOT_FOUND");
		}
	}

	@Autowired
	UserProfileRep userProfileRep;
	
	@RequestMapping(value = "BRRS", method = { RequestMethod.GET, RequestMethod.POST })
	public String brrs(Model md, HttpServletRequest req)

	{
		String userid = (String) req.getSession().getAttribute("USERID");
		System.out.println("The login userid is : " + userid);
		md.addAttribute("menu", " Basel Returns- Monthly Reports");
		String role = userProfileRep.getUserRole(userid);
		md.addAttribute("role", role);
		System.out.println("Role: " + role);
		md.addAttribute("reportlist", rrReportlist.getReportListbrrs());
		return "BRRS/RRReports";

	}

	@RequestMapping(value = "Quarterly", method = { RequestMethod.GET, RequestMethod.POST })
	public String Quarterly(Model md, HttpServletRequest req) {
		String userid = (String) req.getSession().getAttribute("USERID");
		System.out.println("The login userid is : " + userid);
		md.addAttribute("menu", " Basel Returns- Monthly Reports");
		String role = userProfileRep.getUserRole(userid);
		md.addAttribute("role", role);
		System.out.println("Role: " + role);
		md.addAttribute("menu", "Basel Returns- Quarterly Reports");
		System.out.println("count" + rrReportlist.getReportListbrrsQ().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsQ());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "HalfYearly", method = { RequestMethod.GET, RequestMethod.POST })
	public String HalfYearly(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "Basel Returns- HalfYearly Reports");
		String userid = (String) req.getSession().getAttribute("USERID");
		System.out.println("The login userid is : " + userid);
		md.addAttribute("menu", " Basel Returns- Monthly Reports");
		String role = userProfileRep.getUserRole(userid);
		md.addAttribute("role", role);
		System.out.println("Role: " + role);
		System.out.println("count" + rrReportlist.getReportListbrrsH().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsH());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "Pillar3Disclosure", method = { RequestMethod.GET, RequestMethod.POST })
	public String Pillar3Disclosure(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- Pillar 3 Disclosure Reports");
		String userid = (String) req.getSession().getAttribute("USERID");
		System.out.println("The login userid is : " + userid);
		md.addAttribute("menu", " Basel Returns- Monthly Reports");
		String role = userProfileRep.getUserRole(userid);
		md.addAttribute("role", role);
		System.out.println("Role: " + role);
		System.out.println("count" + rrReportlist.getReportListbrrsP3().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsP3());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "PulaCFS", method = { RequestMethod.GET, RequestMethod.POST })
	public String PulaCFS(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- Pula CFS Reports");
		String userid = (String) req.getSession().getAttribute("USERID");
		System.out.println("The login userid is : " + userid);
		md.addAttribute("menu", " Basel Returns- Monthly Reports");
		String role = userProfileRep.getUserRole(userid);
		md.addAttribute("role", role);
		System.out.println("Role: " + role);
		System.out.println("count" + rrReportlist.getReportListbrrsPCFS().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsPCFS());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "DISBMonthlyAndQuaterly", method = { RequestMethod.GET, RequestMethod.POST })
	public String DISBMonthlyAndQuaterly(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- DISB Monthly And Quaterly Reports");
		System.out.println("count" + rrReportlist.getReportListbrrsDMQ().size());
		String userid = (String) req.getSession().getAttribute("USERID");
		System.out.println("The login userid is : " + userid);
		md.addAttribute("menu", " Basel Returns- Monthly Reports");
		String role = userProfileRep.getUserRole(userid);
		md.addAttribute("role", role);
		System.out.println("Role: " + role);
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsDMQ());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "LCR", method = { RequestMethod.GET, RequestMethod.POST })
	public String LCR(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- LCR");
		
		System.out.println("count" + rrReportlist.getReportListbrrsLCR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsLCR());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "SLS", method = { RequestMethod.GET, RequestMethod.POST })
	public String SLS(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- SLS");
		System.out.println("count" + rrReportlist.getReportListbrrsSLS().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsSLS());

		return "BRRS/RRReports";

	}
	
	
	@RequestMapping(value = "CRB", method = { RequestMethod.GET, RequestMethod.POST })
	public String CRB(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- CRB");
		System.out.println("count" + rrReportlist.getReportListbrrsCRB().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsCRB());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "NSFR", method = { RequestMethod.GET, RequestMethod.POST })
	public String NSFR(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- NSFR");
		System.out.println("count" + rrReportlist.getReportListbrrsNSFR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsNSFR());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "CPR", method = { RequestMethod.GET, RequestMethod.POST })
	public String CPR(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- CPR");
		System.out.println("count" + rrReportlist.getReportListbrrsCPR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsCPR());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "FSI", method = { RequestMethod.GET, RequestMethod.POST })
	public String FSI(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- FSI");
		System.out.println("count" + rrReportlist.getReportListbrrsFSI().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsFSI());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "AMLCFT", method = { RequestMethod.GET, RequestMethod.POST })
	public String AMLCFT(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- AMLCFT");
		System.out.println("count" + rrReportlist.getReportListbrrsAML().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsAML());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "DISBAnnualReturn", method = { RequestMethod.GET, RequestMethod.POST })
	public String DISBAnnualReturn(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- DISB Annual Return");
		System.out.println("count" + rrReportlist.getReportListbrrsDAR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsDAR());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "DISBBiannualReturn", method = { RequestMethod.GET, RequestMethod.POST })
	public String DISBBiannualReturn(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- DISB Biannual Return");
		System.out.println("count" + rrReportlist.getReportListbrrsDBR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsDBR());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "BGREPORT", method = { RequestMethod.GET, RequestMethod.POST })
	public String BGREPORT(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- BG REPORT");
		System.out.println("count" + rrReportlist.getReportListbrrsBG().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsBG());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "UFCE", method = { RequestMethod.GET, RequestMethod.POST })
	public String UFCE(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- UFCE");
		System.out.println("count" + rrReportlist.getReportListbrrsUFCE().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsUFCE());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "IRRBB", method = { RequestMethod.GET, RequestMethod.POST })
	public String IRRBB(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- IRRBB");
		System.out.println("count" + rrReportlist.getReportListbrrsIRRBB().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsIRRBB());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "Top100borrower", method = { RequestMethod.GET, RequestMethod.POST })
	public String Top100borrower(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- Top100 borrower");
		System.out.println("count" + rrReportlist.getReportListbrrsTB().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsTB());

		return "BRRS/RRReports";

	}

	@RequestMapping(value = "Top100borrowerArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String Top100borrowerArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- Top100 borrower Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsTB().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsTB());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "IRRBBArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String IRRBBArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- IRRBB Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsIRRBB().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsIRRBB());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "SLSArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String SLSArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- SLS Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsSLS().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsSLS());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "UFCEArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String UFCEArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- UFCE Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsUFCE().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsUFCE());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "BGREPORTArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String BGREPORTArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- BG REPORT Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsBG().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsBG());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "DISBBiannualReturnArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String DISBBiannualReturnArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- DISB Biannual Return Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsDBR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsDBR());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "DISBAnnualReturnArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String DISBAnnualReturnArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- DISB Annual Return Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsDAR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsDAR());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "AMLCFTArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String AMLCFTArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- AMLCFT Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsAML().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsAML());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "FSIArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String FSIArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- FSI Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsFSI().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsFSI());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "CPRArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String CPRArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- CPR Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsCPR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsCPR());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "NSFRArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String NSFRArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- NSFR Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsNSFR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsNSFR());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "LCRArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String LCRArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- LCR Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsLCR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsLCR());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "DISBMonthlyAndQuaterlyArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String DISBMonthlyAndQuaterlyArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- DISB Monthly And Quaterly Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsDMQ().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsDMQ());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "PulaCFSArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String PulaCFSArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- Pula CFS Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsPCFS().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsPCFS());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "Pillar3DisclosureArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String Pillar3DisclosureArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- Pillar 3 Disclosure Archival");
		System.out.println("count" + rrReportlist.getReportListbrrsP3().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsP3());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "MonthlyArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String brrsArchival(Model md, HttpServletRequest req) {
		// String roleId = (String) req.getSession().getAttribute("ROLEID");
		// String domainid = (String) req.getSession().getAttribute("DOMAINID");
		md.addAttribute("menu", "BRRS - BRRS ARCHIVAL");
		System.out.println("count" + rrReportlist.getReportListbrrs().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrs());

		return "BRRS/BRRSArchival";

	}

	@RequestMapping(value = "QuarterlyArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String brrsQuarterlyArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "BRRS - BRRS QUARTERLY ARCHIVAL");

		System.out.println("Quarterly count: " + rrReportlist.getReportListbrrsQ().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsQ());

		return "BRRS/BRRSArchival";
	}

	@RequestMapping(value = "HalfYearlyArchival", method = { RequestMethod.GET, RequestMethod.POST })
	public String brrsHalfYearlyArchival(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "BRRS - BRRS HALFYEARLY ARCHIVAL");

		System.out.println("Half Yearly count: " + rrReportlist.getReportListbrrsH().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsH());

		return "BRRS/BRRSArchival";
	}

	@RequestMapping(value = "Archival", method = { RequestMethod.GET, RequestMethod.POST })
	public String Archival(Model md, @RequestParam(value = "rptcode", required = false) String rptcode,
			HttpServletRequest req) {
		// String roleId = (String) req.getSession().getAttribute("ROLEID");
		// String domainid = (String) req.getSession().getAttribute("DOMAINID");
		RRReport data = rrReportlist.getReportbyrptcode(rptcode);
		md.addAttribute("reportlist", data);
		md.addAttribute("menu", data.getRptDescription());
		md.addAttribute("domain", data.getDomainId());
		md.addAttribute("rptcode", data.getRptCode());
		List<Object> Archivaldata = regulatoryreportservices.getArchival(rptcode);
		md.addAttribute("Archivaldata", Archivaldata);
		md.addAttribute("reportlist", rrReportlist.getReportListbrrs());

		return "BRRS/BRRSArchivalform";

	}

	@RequestMapping(value = "ReportMaster", method = RequestMethod.GET)
	public String reportMaster(Model md, HttpServletRequest req) {

		String userid = (String) req.getSession().getAttribute("USERID");
		// Logging Navigation
		loginServices.SessionLogging("REPORTMAST", "M5", req.getSession().getId(), userid, req.getRemoteAddr(),
				"ACTIVE");

		md.addAttribute("menu", "ReportMaster");
		md.addAttribute("reportList", reportServices.getReportsMaster());
		return "BRRS/ReportMaster";

	}

	@RequestMapping(value = "updateValidity", method = RequestMethod.POST)
	@ResponseBody
	public String updateValidity(@RequestParam("rptCode") String rptCode, String valid, HttpServletRequest rq) {

		String userid = (String) rq.getSession().getAttribute("USERID");
		System.out.println("came to controller");
		return reportServices.updateValidity(rptCode, valid, userid);

	}

	@RequestMapping(value = "BranchMaster", method = RequestMethod.GET)
	public String branchMaster(@RequestParam(required = false) String formmode,
			@RequestParam(required = false) String solId, Model md, HttpServletRequest req) {

		String userid = (String) req.getSession().getAttribute("USERID");
		loginServices.SessionLogging("BRANCHMAST", "M3", req.getSession().getId(), userid, req.getRemoteAddr(),
				"ACTIVE");

		if (formmode == null || formmode.equals("list")) {
			md.addAttribute("formmode", "list");
			md.addAttribute("branchList", bankBranchMasterRepo.GetAllData());
			md.addAttribute("menu", "BANK AND BRANCH MASTER");

		} else if (formmode.equals("add")) {
			md.addAttribute("formmode", "add");
			md.addAttribute("branch", new BankBranchMaster());

		} else if (formmode.equals("edit") || formmode.equals("view") || formmode.equals("delete")) {
			BankBranchMaster branch = bankBranchMasterRepo.findById(solId).orElse(null);
			md.addAttribute("branch", branch);
			md.addAttribute("formmode", formmode);
		}

		return "BRRS/BankBranchMaster";
	}

	@PostMapping("/BranchMaster/save")
	public String saveBranch(@ModelAttribute BankBranchMaster branch, HttpServletRequest req) {
		String userId = (String) req.getSession().getAttribute("USERID");
		bankBranchService.saveBranch(branch, userId);
		return "redirect:/BranchMaster?formmode=list";
	}

	@RequestMapping(value = "BranchMaster/delete", method = RequestMethod.POST)
	@ResponseBody
	public String deleteBranch(@RequestParam("solId") String solId) {
		try {
			bankBranchService.softDeleteBranch(solId);
			return "SUCCESS";
		} catch (Exception e) {
			return "ERROR: " + e.getMessage();
		}
	}

	@RequestMapping(value = "fort", method = { RequestMethod.GET, RequestMethod.POST })
	public String fort(Model md, HttpServletRequest req) {
		// String roleId = (String) req.getSession().getAttribute("ROLEID");
		// String domainid = (String) req.getSession().getAttribute("DOMAINID");
		md.addAttribute("menu", "Fortnightly - BRF Report");
		System.out.println("count" + rrReportlist.getReportListFORTNIGHTLY().size());
		md.addAttribute("reportlist", rrReportlist.getReportListFORTNIGHTLY());

		return "BRF/RRReports";

	}

	@RequestMapping(value = "BRFValidations", method = { RequestMethod.GET, RequestMethod.POST })
	public String BRFValidations(Model md, @RequestParam(value = "rptcode", required = false) String rptcode,
			@RequestParam(value = "todate", required = false) String todate, HttpServletRequest req) {
		String roleId = (String) req.getSession().getAttribute("ROLEID");

		// md.addAttribute("reportvalue", "RBS Reports");
		// md.addAttribute("reportid", "RBSReports");

		String domainid = (String) req.getSession().getAttribute("DOMAINID");
		// md.addAttribute("reportsflag", "reportsflag");
		// md.addAttribute("menu", "RBS Data Maintenance");

		md.addAttribute("reportlist", brrsvalidationsRepo.getValidationList(rptcode));
		md.addAttribute("reportlist1", rrReportlist.getReportbyrptcode(rptcode));
		md.addAttribute("RoleId", roleId);

		// md.addAttribute("rpt_date", todate);
		return "BRF/BRFValidations";
	}

	@RequestMapping(value = "SourceDataMap", method = { RequestMethod.GET, RequestMethod.POST })
	public String SourceDataMap(@RequestParam(required = false) String formmode,
			@RequestParam(required = false) String id, @RequestParam(required = false) String fileType,
			@RequestParam(required = false) String reportDate,
			@RequestParam(value = "page", required = false, defaultValue = "0") int page,
			@RequestParam(value = "size", required = false, defaultValue = "100") int size, Model md) {

		md.addAttribute("menu", "General Master Table");
		md.addAttribute("menuname", "General Master Table");
		md.addAttribute("formmode", formmode != null ? formmode : "list");

		int offset = page * size;
		List<GeneralMasterEntity> list;
		int totalRecords = 0;
		System.out.println("file type is : " + fileType);
		if (fileType == null || fileType.trim().isEmpty()) {
			fileType = "MCBL";
		}

		if (formmode == null || formmode.equals("list")) {

			switch (fileType) {
			case "MCBL":
				list = (reportDate != null && !reportDate.isEmpty())
						? GeneralMasterRepos.findByMcblFlag(reportDate, offset, size)
						: GeneralMasterRepos.findByMcblFlag(null, offset, size);
				totalRecords = GeneralMasterRepos.countByMcblFlag(reportDate);
				break;
			case "BLBF":
				list = (reportDate != null && !reportDate.isEmpty())
						? GeneralMasterRepos.findByBlbfFlag(reportDate, offset, size)
						: GeneralMasterRepos.findByBlbfFlag(null, offset, size);
				totalRecords = GeneralMasterRepos.countByBlbfFlag(reportDate);
				break;
			case "BDGF":
				list = (reportDate != null && !reportDate.isEmpty())
						? GeneralMasterRepos.findByBdgfFlag(reportDate, offset, size)
						: GeneralMasterRepos.findByBdgfFlag(null, offset, size);
				totalRecords = GeneralMasterRepos.countByBdgfFlag(reportDate);
				break;
			case "BFDB":
				list = (reportDate != null && !reportDate.isEmpty())
						? GeneralMasterRepos.findByBfdbFlag(reportDate, offset, size)
						: GeneralMasterRepos.findByBfdbFlag(null, offset, size);
				totalRecords = GeneralMasterRepos.countByBfdbFlag(reportDate);
				break;
			default:
				list = new ArrayList<>();
				totalRecords = 0;
				break;
			}

			int totalPages = (int) Math.ceil((double) totalRecords / size);

			md.addAttribute("list", list);
			md.addAttribute("pagination", "YES");
			md.addAttribute("currentPage", page);
			md.addAttribute("totalPages", totalPages);
			md.addAttribute("fileType", fileType);
			md.addAttribute("reportDate", reportDate);

		} else if (formmode.equals("add")) {
			md.addAttribute("menuname", "MCBL Main - Add");
			md.addAttribute("formmode", "add");
			md.addAttribute("fileType", fileType);

		} else { // edit/view/delete
			GeneralMasterEntity entity = GeneralMasterRepos.findByIdNative(id);
			md.addAttribute("list", entity);
			md.addAttribute("formmode", formmode);
			md.addAttribute("fileType", fileType);
			md.addAttribute("menuname", "General Master Table - " + formmode.toUpperCase());
		}

		return "Source_Data_Mapping";
	}

//	@RequestMapping(value = "SLSREPORT", method = {RequestMethod.GET, RequestMethod.POST})
//	public ModelAndView SLSREPORT(
//	        @RequestParam(required = false) String currency,
//	        @RequestParam(required = false) String reportdate,
//	        @RequestParam(required = false) String formmode,
//	        @RequestParam(defaultValue = "0") int page,
//	        @RequestParam(defaultValue = "100") int size) {
//
//	    return getRT_SLSView(currency, reportdate, formmode, page, size);
//	}

	@Autowired
	private BRRS_SLS_INPUT_SHT_ReportService BRRS_SLS_INPUT_SHT_reportservice;

	/*
	 * @RequestMapping(value = "SLSREPORT", method = { RequestMethod.GET,
	 * RequestMethod.POST }) public ModelAndView SLSREPORT(@RequestParam(required =
	 * false) String todate, // Key changed from fromdate/asondate // to todate
	 * 
	 * @RequestParam(required = false) String currency, @RequestParam(required =
	 * false) String formmode,
	 * 
	 * @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue =
	 * "100") int size) {
	 * 
	 * Pageable pageable = PageRequest.of(page, size);
	 * 
	 * // Call service. formmode (summary/Detail) maps to dtltype return
	 * BRRS_SLS_INPUT_SHT_reportservice.getSLSView("SLS", null, todate, currency,
	 * formmode, pageable); }
	 */

	@RequestMapping(value = "ReferCodeMast", method = { RequestMethod.GET, RequestMethod.POST })
	public String ReferCodeMast(@RequestParam(required = false) String formmode,
			@RequestParam(required = false) String id,
			@RequestParam(value = "page", required = false, defaultValue = "0") int page,
			@RequestParam(value = "size", required = false, defaultValue = "100") int size, Model md) {

		md.addAttribute("menu", "Reference Code Master");
		md.addAttribute("menuname", "Referance Code Master");
		md.addAttribute("formmode", "list");

		int offset = page * size;
		List<MCBL_Main_Entity> lists = MCBL_Main_Reps.getdatabydateList(offset, size);

		// ✅ Declare totalRecords here
		int totalRecords = MCBL_Main_Reps.countAll();
		int totalPages = (int) Math.ceil((double) totalRecords / size);

		List<String> RptCodes = BRRS_Report_Mast_Reps.getRptCode();

		md.addAttribute("RptCodes", RptCodes);

		md.addAttribute("MCBL_List", lists);
		md.addAttribute("pagination", "YES");
		md.addAttribute("currentPage", page);
		md.addAttribute("totalPages", totalPages);

		return "Reference_Code_Master.html";
	}

	@RequestMapping(value = "MCBL", method = { RequestMethod.GET, RequestMethod.POST })
	public String MCBL(@RequestParam(required = false) String formmode, @RequestParam(required = false) String tranid,
			@RequestParam(required = false) Optional<Integer> page,
			@RequestParam(value = "size", required = false) Optional<Integer> size, Model md, HttpServletRequest req,
			@RequestParam(value = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		md.addAttribute("activeMenu", "Reports");
		md.addAttribute("activePage", "CentralBank");
		String USERID = (String) req.getSession().getAttribute("USERID");
		md.addAttribute("USERID", USERID);
		logger.info("==> Entered MCBL controller || Formmode: {}", formmode);

		LocalDate today = LocalDate.now();
		Date defaultDate = java.sql.Date.valueOf(today);

		try {
			if (formmode == null || formmode.equals("add")) {
				// List<INR_Reporting_Branch_Entity> customerList = new ArrayList<>();
				String currentDateString = null;
				if (date == null) {
					// If no date provided → use today's date
					// customerList = INR_Reporting_Branch_Reps.Getcurrentdaydetail(defaultDate);
					// logger.info("Fetched {} records for default date: {}", customerList.size(),
					// defaultDate);
					currentDateString = today.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
				} else {
					// Convert LocalDate param → SQL Date
					Date sqlDate = java.sql.Date.valueOf(date);
					// customerList = INR_Reporting_Branch_Reps.Getcurrentdaydetail(sqlDate);
					// logger.info("Fetched {} records for provided date: {}", customerList.size(),
					// sqlDate);

					currentDateString = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
				}
				md.addAttribute("currentdate", currentDateString);
				md.addAttribute("menu", "MCBL - List");
				// md.addAttribute("customersplratedetail", customerList);
				md.addAttribute("currentdate", currentDateString);
				md.addAttribute("formmode", "add");
			} else if (formmode.equals("list")) {
				List<Date> reportDates = mcblRep.findDistinctReportDates();
				md.addAttribute("reportDates", reportDates);
				md.addAttribute("menu", "File Upload - List");
				md.addAttribute("formmode", "list");
			}

		} catch (Exception e) {
			logger.error("Error in  MCBL controller: {}", e.getMessage(), e);
			md.addAttribute("errorMessage", "Error loading MCBL page. Please contact administrator.");
		}

		logger.info("<== Exiting MCBL controller");
		return "MCBL";
	}

	// Getting Details by report date for view and download for MCBL IN FILE UPLOAD
	@GetMapping("/fetchMCBLRecords")
	public String fetchMCBLRecords(@RequestParam String reportDate, Model md) {
		System.out.println("Came to controller with report date: " + reportDate);

		// Fetch records from repository
		List<MCBL_Entity> lists = mcblRep.findRecordsByReportDate(reportDate);

		// Add data to model
		md.addAttribute("MCBL_List", lists);
		md.addAttribute("selectedReportDate", reportDate);

		List<Date> reportDates = mcblRep.findDistinctReportDates();
		md.addAttribute("reportDates", reportDates);

		md.addAttribute("formmode", "list");
		// Return the same view (page name)
		return "MCBL"; // change this to your actual HTML/Thymeleaf page name
	}

	@Autowired
	MCBL_Services MCBL_Servicess;

	/*
	 * @PostMapping("addmcbl")
	 * 
	 * @ResponseBody public String addmcbl(@ModelAttribute MultipartFile file, Model
	 * md,String reportDate, HttpServletRequest rq ) {
	 * logger.info("==> Entered MCBL method"); String userid = (String)
	 * rq.getSession().getAttribute("USERID"); String username = (String)
	 * rq.getSession().getAttribute("USERNAME"); try { String msg =
	 * MCBL_Servicess.addMCBL( file, userid, username,reportDate);
	 * logger.info("MCBL result: {}", msg); return msg; } catch (Exception e) {
	 * logger.error("Error occurred while Add MCBL: {}", e.getMessage(), e); return
	 * "Error Occurred. Please contact Administrator."; } }
	 * 
	 * 
	 * /* //BDGF
	 * 
	 * @RequestMapping(value = "BDGF", method = { RequestMethod.GET,
	 * RequestMethod.POST }) public String BDGF(@RequestParam(required = false)
	 * String formmode,
	 * 
	 * @RequestParam(required = false) String tranid, @RequestParam(required =
	 * false) Optional<Integer> page,
	 * 
	 * @RequestParam(value = "size", required = false) Optional<Integer> size, Model
	 * md, HttpServletRequest req,
	 * 
	 * @RequestParam(value = "date", required = false) @DateTimeFormat(iso =
	 * DateTimeFormat.ISO.DATE) LocalDate date) { md.addAttribute("activeMenu",
	 * "Reports"); md.addAttribute("activePage", "CentralBank"); String USERID =
	 * (String) req.getSession().getAttribute("USERID"); md.addAttribute("USERID",
	 * USERID); logger.info("==> Entered BDGF controller || Formmode: {}",
	 * formmode);
	 * 
	 * LocalDate today = LocalDate.now(); Date defaultDate =
	 * java.sql.Date.valueOf(today);
	 * 
	 * try { if (formmode == null || formmode.equals("list")) {
	 * //List<INR_Reporting_Branch_Entity> customerList = new ArrayList<>(); String
	 * currentDateString = null; if (date == null) { // If no date provided → use
	 * today's date //customerList =
	 * INR_Reporting_Branch_Reps.Getcurrentdaydetail(defaultDate);
	 * //logger.info("Fetched {} records for default date: {}", customerList.size(),
	 * defaultDate); currentDateString =
	 * today.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")); } else { // Convert
	 * LocalDate param → SQL Date Date sqlDate = java.sql.Date.valueOf(date);
	 * //customerList = INR_Reporting_Branch_Reps.Getcurrentdaydetail(sqlDate);
	 * //logger.info("Fetched {} records for provided date: {}",
	 * customerList.size(), sqlDate);
	 * 
	 * currentDateString = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")); }
	 * md.addAttribute("currentdate", currentDateString); md.addAttribute("menu",
	 * "Blank Deposit General Format - List");
	 * //md.addAttribute("customersplratedetail", customerList);
	 * md.addAttribute("currentdate", currentDateString);
	 * md.addAttribute("formmode", "list"); } else if (formmode.equals("add")) {
	 * md.addAttribute("menu", "Blank Deposit General Format - Add");
	 * md.addAttribute("formmode", "add"); }
	 * 
	 * } catch (Exception e) { logger.error("Error in  BDGF controller: {}",
	 * e.getMessage(), e); md.addAttribute("errorMessage",
	 * "Error loading BDGF page. Please contact administrator."); }
	 * 
	 * logger.info("<== Exiting BDGF controller"); return "BDGF"; }
	 * 
	 * 
	 * 
	 * 
	 * /* @PostMapping("addBDGF")
	 * 
	 * @ResponseBody public String addBDGF(@ModelAttribute MultipartFile file, Model
	 * md, HttpServletRequest rq) { logger.info("==> Entered BDGF method");
	 * 
	 * String userid = (String) rq.getSession().getAttribute("USERID"); String
	 * username = (String) rq.getSession().getAttribute("USERNAME");
	 * 
	 * try { String msg = BDGF_Servicess.addBDGF(file, userid, username);
	 * logger.info("BDGF result: {}", msg); return msg; } catch (Exception e) {
	 * logger.error("Error occurred while Add BDGF: {}", e.getMessage(), e); return
	 * "Error Occurred. Please contact Administrator."; } }
	 * 
	 */

	// BFDB
	/*
	 * @RequestMapping(value = "BFDB", method = { RequestMethod.GET,
	 * RequestMethod.POST }) public String BFDB(@RequestParam(required = false)
	 * String formmode,
	 * 
	 * @RequestParam(required = false) String tranid, @RequestParam(required =
	 * false) Optional<Integer> page,
	 * 
	 * @RequestParam(value = "size", required = false) Optional<Integer> size, Model
	 * md, HttpServletRequest req,
	 * 
	 * @RequestParam(value = "date", required = false) @DateTimeFormat(iso =
	 * DateTimeFormat.ISO.DATE) LocalDate date) { md.addAttribute("activeMenu",
	 * "Reports"); md.addAttribute("activePage", "CentralBank"); String USERID =
	 * (String) req.getSession().getAttribute("USERID"); md.addAttribute("USERID",
	 * USERID); logger.info("==> Entered BFDB controller || Formmode: {}",
	 * formmode);
	 * 
	 * LocalDate today = LocalDate.now();
	 * 
	 * try { if (formmode == null || formmode.equals("list")) {
	 * md.addAttribute("menu", "MCBL Main"); md.addAttribute("menuname",
	 * "MCBL Main"); md.addAttribute("formmode", "list");
	 * 
	 * int offset = page * size; List<MCBL_Main_Entity> lists =
	 * MCBL_Main_Reps.getdatabydateList(offset, size);
	 * 
	 * // ✅ Declare totalRecords here int totalRecords = MCBL_Main_Reps.countAll();
	 * int totalPages = (int) Math.ceil((double) totalRecords / size);
	 * 
	 * md.addAttribute("MCBL_List", lists); md.addAttribute("pagination", "YES");
	 * md.addAttribute("currentPage", page); md.addAttribute("totalPages",
	 * totalPages); } else if (formmode.equals("add")) { md.addAttribute("menuname",
	 * "MCBL Main- Add"); md.addAttribute("formmode", "add");
	 * 
	 * } else if (formmode.equals("edit")) { md.addAttribute("menuname",
	 * "MCBL Main- Edit"); md.addAttribute("formmode", "edit");
	 * md.addAttribute("MCBL_List", MCBL_Main_Reps.findById(id).orElse(null));
	 * 
	 * } else if (formmode.equals("view")) { md.addAttribute("menuname",
	 * "MCBL Main- Inquiry"); md.addAttribute("formmode", "view");
	 * md.addAttribute("MCBL_List", MCBL_Main_Reps.findById(id).orElse(null));
	 * 
	 * } else if (formmode.equals("delete")) { md.addAttribute("menuname",
	 * "MCBL Main- Delete"); md.addAttribute("formmode", "delete");
	 * md.addAttribute("MCBL_List", MCBL_Main_Reps.findById(id).orElse(null)); }
	 * 
	 * return "Source_Data_Mapping"; }
	 */

	/*
	 * @RequestMapping(value = "ReferCodeMast", method = { RequestMethod.GET,
	 * RequestMethod.POST }) public String ReferCodeMast(@RequestParam(required =
	 * false) String formmode,
	 * 
	 * @RequestParam(required = false) String id,
	 * 
	 * @RequestParam(value = "page", required = false, defaultValue = "0") int page,
	 * 
	 * @RequestParam(value = "size", required = false, defaultValue = "100") int
	 * size, Model md) {
	 * 
	 * md.addAttribute("menu", "Reference Code Master"); md.addAttribute("menuname",
	 * "Referance Code Master"); md.addAttribute("formmode", "list");
	 * 
	 * int offset = page * size; List<MCBL_Main_Entity> lists =
	 * MCBL_Main_Reps.getdatabydateList(offset, size);
	 * 
	 * // ✅ Declare totalRecords here int totalRecords = MCBL_Main_Reps.countAll();
	 * int totalPages = (int) Math.ceil((double) totalRecords / size);
	 * 
	 * List<String> RptCodes = BRRS_Report_Mast_Reps.getRptCode();
	 * 
	 * md.addAttribute("RptCodes", RptCodes);
	 * 
	 * md.addAttribute("MCBL_List", lists); md.addAttribute("pagination", "YES");
	 * md.addAttribute("currentPage", page); md.addAttribute("totalPages",
	 * totalPages);
	 * 
	 * return "Reference_Code_Master.html"; }
	 */
	/*
	 * @RequestMapping(value = "MCBL", method = { RequestMethod.GET,
	 * RequestMethod.POST }) public String MCBL(@RequestParam(required = false)
	 * String formmode, @RequestParam(required = false) String tranid,
	 * 
	 * @RequestParam(required = false) Optional<Integer> page,
	 * 
	 * @RequestParam(value = "size", required = false) Optional<Integer> size, Model
	 * md, HttpServletRequest req,
	 * 
	 * @RequestParam(value = "date", required = false) @DateTimeFormat(iso =
	 * DateTimeFormat.ISO.DATE) LocalDate date) { md.addAttribute("activeMenu",
	 * "Reports"); md.addAttribute("activePage", "CentralBank"); String USERID =
	 * (String) req.getSession().getAttribute("USERID"); md.addAttribute("USERID",
	 * USERID); logger.info("==> Entered MCBL controller || Formmode: {}",
	 * formmode);
	 * 
	 * LocalDate today = LocalDate.now(); Date defaultDate =
	 * java.sql.Date.valueOf(today);
	 * 
	 * try { if (formmode == null || formmode.equals("add")) { //
	 * List<INR_Reporting_Branch_Entity> customerList = new ArrayList<>(); String
	 * currentDateString = null; if (date == null) { // If no date provided → use
	 * today's date // customerList =
	 * INR_Reporting_Branch_Reps.Getcurrentdaydetail(defaultDate); //
	 * logger.info("Fetched {} records for default date: {}", customerList.size(),
	 * // defaultDate); currentDateString =
	 * today.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")); } else { // Convert
	 * LocalDate param → SQL Date Date sqlDate = java.sql.Date.valueOf(date); //
	 * customerList = INR_Reporting_Branch_Reps.Getcurrentdaydetail(sqlDate); //
	 * logger.info("Fetched {} records for provided date: {}", customerList.size(),
	 * // sqlDate);
	 * 
	 * currentDateString = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")); }
	 * md.addAttribute("currentdate", currentDateString); md.addAttribute("menu",
	 * "MCBL - List"); // md.addAttribute("customersplratedetail", customerList);
	 * md.addAttribute("currentdate", currentDateString);
	 * md.addAttribute("formmode", "add"); } else if (formmode.equals("list")) {
	 * List<Date> reportDates = mcblRep.findDistinctReportDates();
	 * md.addAttribute("reportDates", reportDates); md.addAttribute("menu",
	 * "File Upload - List"); md.addAttribute("formmode", "list"); }
	 * 
	 * } catch (Exception e) { logger.error("Error in  MCBL controller: {}",
	 * e.getMessage(), e); md.addAttribute("errorMessage",
	 * "Error loading MCBL page. Please contact administrator."); }
	 * 
	 * logger.info("<== Exiting MCBL controller"); return "MCBL"; }
	 */

	@GetMapping("/getReportDatesByFileType")
	@ResponseBody
	public List<String> getReportDatesByFileType(@RequestParam String fileType) {
		List<Date> reportDates = new ArrayList<>();

		switch (fileType) {
		case "MCBL":
			reportDates = GeneralMasterRepos.findDistinctReportDatesMCBL();
			break;
		case "DEPOSIT_GENERAL":
			reportDates = GeneralMasterRepos.findDistinctReportDatesDepG();
			break;
		case "LOAN_BOOK":
			reportDates = GeneralMasterRepos.findDistinctReportDatesLoan();
			break;

		case "DEPOSIT_BOOK":
			reportDates = GeneralMasterRepos.findDistinctReportDatesDepB();
			break;
		}

		// Convert Date -> formatted String
		SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
		return reportDates.stream().map(sdf::format).collect(Collectors.toList());
	}

	// Getting Details by report date for view and download for MCBL IN FILE UPLOAD
	/*
	 * @GetMapping("/fetchMCBLRecords") public String fetchMCBLRecords(@RequestParam
	 * String reportDate,
	 * 
	 * @RequestParam(required = false) String fileType, Model md) {
	 * System.out.println("Came to controller with report date: " + reportDate);
	 * 
	 * // Fetch records from repository List<MCBL_Entity> lists =
	 * mcblRep.findRecordsByReportDate(reportDate);
	 * 
	 * // Add data to model md.addAttribute("MCBL_List", lists);
	 * md.addAttribute("selectedReportDate", reportDate);
	 * 
	 * List<Date> reportDates = mcblRep.findDistinctReportDates();
	 * md.addAttribute("reportDates", reportDates);
	 * 
	 * md.addAttribute("selectedFileType", fileType); // add this
	 * 
	 * md.addAttribute("formmode", "list"); // Return the same view (page name)
	 * return "MCBL"; // change this to your actual HTML/Thymeleaf page name }
	 */

	@GetMapping("/fetchRecords")
	public String fetchRecords(@RequestParam String reportDate, @RequestParam String fileType, Model md)
			throws ParseException {

		System.out.println("Fetching records for type: " + fileType + " and date: " + reportDate);

		// UI format : yyyy-MM-dd
		SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd");

		Date parsedDate = inputFormat.parse(reportDate);

		// Only for display purpose
		SimpleDateFormat displayFormat = new SimpleDateFormat("dd-MM-yyyy");
		String formattedDate = displayFormat.format(parsedDate);

		System.out.println("Date going to pass : " + formattedDate);

		md.addAttribute("selectedReportDate", formattedDate);
		md.addAttribute("selectedFileType", fileType);
		md.addAttribute("formmode", "list");

		switch (fileType) {

		case "MCBL":

			List<GeneralMasterEntity> mcblList = GeneralMasterRepos.findMCBLRecordsByReportDate(parsedDate);

			System.out.println("MCBL Size is : " + mcblList.size());

			md.addAttribute("MCBL_List", mcblList);
			md.addAttribute("reportDates", GeneralMasterRepos.findDistinctReportDatesMCBL());
			break;

		case "DEPOSIT_BOOK":

			List<GeneralMasterEntity> bfdbList = GeneralMasterRepos.findDepBRecordsByReportDate(parsedDate);

			System.out.println("Deposit Book Size is : " + bfdbList.size());

			md.addAttribute("BFDB_List", bfdbList);
			md.addAttribute("reportDates", GeneralMasterRepos.findDistinctReportDatesDepB());
			break;

		case "DEPOSIT_GENERAL":

			List<GeneralMasterEntity> bdgfList = GeneralMasterRepos.findDepGRecordsByReportDate(parsedDate);

			System.out.println("Deposit General Size is : " + bdgfList.size());

			md.addAttribute("BDGF_List", bdgfList);
			md.addAttribute("reportDates", GeneralMasterRepos.findDistinctReportDatesDepG());
			break;

		case "LOAN_BOOK":

			List<GeneralMasterEntity> blbfList = GeneralMasterRepos.findLoanBRecordsByReportDate(parsedDate);

			System.out.println("Loan Book Size is : " + blbfList.size());

			md.addAttribute("BLBF_List", blbfList);
			md.addAttribute("reportDates", GeneralMasterRepos.findDistinctReportDatesLoan());
			break;
		}

		return "MCBL";
	}

	@GetMapping("/vieAddDel")
	public String viewAddDel(Model model) {
		System.out.println("came to controller");
		model.addAttribute("accountTrackList", accountTrackRepo.findAll());
		model.addAttribute("selectedFileType", "AD");
		return "MCBL";
	}

	// =================== START REPORT ===================
	@GetMapping("/startreport")
	@ResponseBody
	public String startReport(@RequestParam String filename, @RequestParam String todate) {
		String jobId = UUID.randomUUID().toString();
		System.out.println("Starting async report generation for: " + filename);

		if ("MCBL".equalsIgnoreCase(filename)) {
			MCBL_Servicess.generateReportAsync(jobId, filename, todate);
		} else if ("LOAN_BOOK".equalsIgnoreCase(filename)) {
			BLBF_Servicess.generateLoanBookReportAsync(jobId, filename, todate);
		} else if ("DEPOSIT_GENERAL".equalsIgnoreCase(filename)) {
			BDGF_Servicess.generateDepositGeneralReportAsync(jobId, filename, todate);
		} else if ("DEPOSIT_BOOK".equalsIgnoreCase(filename)) {
			BFDB_Servicess.generateDepositBookReportAsync(jobId, filename, todate);
		} else {
			return "INVALID_FILENAME";
		}

		return jobId; // Return jobId to track progress
	}

	// =================== CHECK REPORT STATUS ===================
	@GetMapping("/checkreport")
	public ResponseEntity<String> checkReport(@RequestParam String jobId, @RequestParam String filename) {

		byte[] report = null;

		if ("MCBL".equalsIgnoreCase(filename)) {
			report = MCBL_Servicess.getReport(jobId);
		} else if ("LOAN_BOOK".equalsIgnoreCase(filename)) {
			report = BLBF_Servicess.getReport(jobId);
		} else if ("DEPOSIT_GENERAL".equalsIgnoreCase(filename)) {
			report = BDGF_Servicess.getReport(jobId);
		} else if ("DEPOSIT_BOOK".equalsIgnoreCase(filename)) {
			report = BFDB_Servicess.getReport(jobId);
		} else {
			return ResponseEntity.badRequest().body("INVALID_FILENAME");
		}

		if (report == null) {
			return ResponseEntity.ok("PROCESSING");
		}
		return ResponseEntity.ok("READY");
	}

	// =================== DOWNLOAD REPORT ===================
	@GetMapping("/downloaddetailExcel")
	public ResponseEntity<byte[]> downloadDetailExcel(@RequestParam String jobId, @RequestParam String filename) {

		byte[] data = null;

		if ("MCBL".equalsIgnoreCase(filename)) {
			data = MCBL_Servicess.getReport(jobId);
		} else if ("LOAN_BOOK".equalsIgnoreCase(filename)) {
			data = BLBF_Servicess.getReport(jobId);
		} else if ("DEPOSIT_GENERAL".equalsIgnoreCase(filename)) {
			data = BDGF_Servicess.getReport(jobId);
		} else if ("DEPOSIT_BOOK".equalsIgnoreCase(filename)) {
			data = BFDB_Servicess.getReport(jobId);
		} else {
			return ResponseEntity.badRequest().build();
		}

		if (data == null || data.length == 0) {
			return ResponseEntity.noContent().build();
		}

		return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename + ".xlsx")
				.contentType(MediaType.APPLICATION_OCTET_STREAM).body(data);
	}

	/*
	 * @PostMapping("addmcbl")
	 * 
	 * @ResponseBody public String addmcbl(@ModelAttribute MultipartFile file, Model
	 * md, String reportDate, HttpServletRequest rq) {
	 * logger.info("==> Entered MCBL method"); String userid = (String)
	 * rq.getSession().getAttribute("USERID"); String username = (String)
	 * rq.getSession().getAttribute("USERNAME"); try { String msg =
	 * MCBL_Servicess.addMCBL(file, userid, username, reportDate);
	 * logger.info("MCBL result: {}", msg); return msg; } catch (Exception e) {
	 * logger.error("Error occurred while Add MCBL: {}", e.getMessage(), e); return
	 * "Error Occurred. Please contact Administrator."; } }
	 */
	@PostMapping("/startMCBLUpload")
	@ResponseBody
	public String startMCBLUpload(@RequestParam("file") MultipartFile file,
			@RequestParam("reportDate") String reportDate, HttpServletRequest rq) {
		String userid = (String) rq.getSession().getAttribute("USERID");
		String username = (String) rq.getSession().getAttribute("USERNAME");
		String jobId = UUID.randomUUID().toString();

		try {
			MCBL_Servicess.initializeJobStatus(jobId, file, userid, username, reportDate);
			return jobId;
		} catch (Exception e) {
			e.printStackTrace();
			return "ERROR_STARTING_JOB";
		}
	}

	@GetMapping("/checkMCBLUpload")
	@ResponseBody
	public ResponseEntity<String> checkMCBLUpload(@RequestParam String jobId) {
		String status = MCBL_Servicess.getJobStatus(jobId);
		if (status.startsWith("COMPLETED:") || status.startsWith("ERROR:"))
			return ResponseEntity.ok(status);
		if (status.equals("PROCESSING"))
			return ResponseEntity.ok("PROCESSING");
		return ResponseEntity.ok("NOT_FOUND");
	}

	// BDGF
	@RequestMapping(value = "BDGF", method = { RequestMethod.GET, RequestMethod.POST })
	public String BDGF(@RequestParam(required = false) String formmode, @RequestParam(required = false) String tranid,
			@RequestParam(required = false) Optional<Integer> page,
			@RequestParam(value = "size", required = false) Optional<Integer> size, Model md, HttpServletRequest req,
			@RequestParam(value = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		md.addAttribute("activeMenu", "Reports");
		md.addAttribute("activePage", "CentralBank");
		String USERID = (String) req.getSession().getAttribute("USERID");
		md.addAttribute("USERID", USERID);
		logger.info("==> Entered BDGF controller || Formmode: {}", formmode);

		LocalDate today = LocalDate.now();
		Date defaultDate = java.sql.Date.valueOf(today);

		try {
			if (formmode == null || formmode.equals("list")) {
				// List<INR_Reporting_Branch_Entity> customerList = new ArrayList<>();
				String currentDateString = null;
				if (date == null) {
					// If no date provided → use today's date
					// customerList = INR_Reporting_Branch_Reps.Getcurrentdaydetail(defaultDate);
					// logger.info("Fetched {} records for default date: {}", customerList.size(),
					// defaultDate);
					currentDateString = today.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
				} else {
					// Convert LocalDate param → SQL Date
					Date sqlDate = java.sql.Date.valueOf(date);
					// customerList = INR_Reporting_Branch_Reps.Getcurrentdaydetail(sqlDate);
					// logger.info("Fetched {} records for provided date: {}", customerList.size(),
					// sqlDate);

					currentDateString = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
				}
				md.addAttribute("currentdate", currentDateString);
				md.addAttribute("menu", "Blank Deposit General Format - List");
				// md.addAttribute("customersplratedetail", customerList);
				md.addAttribute("currentdate", currentDateString);
				md.addAttribute("formmode", "list");
			} else if (formmode.equals("add")) {
				md.addAttribute("menu", "Blank Deposit General Format - Add");
				md.addAttribute("formmode", "add");
			}

		} catch (Exception e) {
			logger.error("Error in  BDGF controller: {}", e.getMessage(), e);
			md.addAttribute("errorMessage", "Error loading BDGF page. Please contact administrator.");
		}

		logger.info("<== Exiting BDGF controller");
		return "BDGF";
	}

	@PostMapping("/startBDGFUpload")
	@ResponseBody
	public String startBDGFUpload(@RequestParam("file") MultipartFile file, HttpServletRequest rq) {
		String userid = (String) rq.getSession().getAttribute("USERID");
		String username = (String) rq.getSession().getAttribute("USERNAME");
		String jobId = UUID.randomUUID().toString();

		try {
			BDGF_Servicess.initializeJobStatus(jobId, file, userid, username);
			return jobId;
		} catch (Exception e) {
			return "ERROR_STARTING_JOB";
		}
	}

	@GetMapping("/checkBDGFUpload")
	@ResponseBody
	public ResponseEntity<String> checkBDGFUpload(@RequestParam String jobId) {
		String status = BDGF_Servicess.getJobStatus(jobId);
		if (status.startsWith("COMPLETED:") || status.startsWith("ERROR:"))
			return ResponseEntity.ok(status);
		if (status.equals("PROCESSING"))
			return ResponseEntity.ok("PROCESSING");
		return ResponseEntity.ok("NOT_FOUND");
	}

	// BFDB

	@RequestMapping(value = "BFDB", method = { RequestMethod.GET, RequestMethod.POST })
	public String BFDB(@RequestParam(required = false) String formmode, @RequestParam(required = false) String tranid,
			@RequestParam(required = false) Optional<Integer> page,
			@RequestParam(value = "size", required = false) Optional<Integer> size, Model md, HttpServletRequest req,
			@RequestParam(value = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		md.addAttribute("activeMenu", "Reports");
		md.addAttribute("activePage", "CentralBank");
		String USERID = (String) req.getSession().getAttribute("USERID");
		md.addAttribute("USERID", USERID);
		logger.info("==> Entered BFDB controller || Formmode: {}", formmode);

		LocalDate today = LocalDate.now();

		try {
			if (formmode == null || formmode.equals("list")) {

				md.addAttribute("formmode", "list");
			} else if (formmode.equals("add")) {
				md.addAttribute("menu", "Blank Deposit Format Book  - Add");
				md.addAttribute("formmode", "add");
			}

		} catch (Exception e) {
			logger.error("Error in  BFDB controller: {}", e.getMessage(), e);
			md.addAttribute("errorMessage", "Error loading BFDB page. Please contact administrator.");
		}

		logger.info("<== Exiting BFDB controller");
		return "BFDB";
	}

	@PostMapping("/startBFDBUpload")
	@ResponseBody
	public String startBFDBUpload(@RequestParam("file") MultipartFile file, HttpServletRequest rq) {
		String userid = (String) rq.getSession().getAttribute("USERID");
		String username = (String) rq.getSession().getAttribute("USERNAME");
		String jobId = UUID.randomUUID().toString();

		try {
			BFDB_Servicess.initializeJobStatus(jobId, file, userid, username);
			logger.info("BFDB job {} initialized and started.", jobId);
			return jobId;
		} catch (Exception e) {
			logger.error("Error starting BFDB upload: {}", e.getMessage(), e);
			return "ERROR_STARTING_JOB";
		}
	}

	// ==========================================================
	// NEW ENDPOINT TO CHECK UPLOAD STATUS
	// ==========================================================
	@GetMapping("/checkBFDBUpload")
	public ResponseEntity<String> checkBFDBUpload(@RequestParam String jobId) {

		String status = BFDB_Servicess.getJobStatus(jobId);
		System.out.println("checking controller");
		// The service returns: "PROCESSING", "NOT_FOUND", "COMPLETED:..." or
		// "ERROR:..."
		if (status.startsWith("COMPLETED:") || status.startsWith("ERROR:")) {
			// Send final status/result message
			return ResponseEntity.ok(status);
		}
		if (status.equals("PROCESSING")) {
			return ResponseEntity.ok("PROCESSING");
		}

		return ResponseEntity.ok("NOT_FOUND"); // Should rarely happen if the client polls correctly
	}

	// BLBF

	@RequestMapping(value = "BLBF", method = { RequestMethod.GET, RequestMethod.POST })
	public String BLBF(@RequestParam(required = false) String formmode, @RequestParam(required = false) String tranid,
			@RequestParam(required = false) Optional<Integer> page,
			@RequestParam(value = "size", required = false) Optional<Integer> size, Model md, HttpServletRequest req,
			@RequestParam(value = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		md.addAttribute("activeMenu", "Reports");
		md.addAttribute("activePage", "CentralBank");
		String USERID = (String) req.getSession().getAttribute("USERID");
		md.addAttribute("USERID", USERID);
		logger.info("==> Entered BLBF controller || Formmode: {}", formmode);

		LocalDate today = LocalDate.now();

		try {
			if (formmode == null || formmode.equals("list")) {

				md.addAttribute("formmode", "list");
			} else if (formmode.equals("add")) {
				md.addAttribute("menu", "Blank Loan Book Format - Add");
				md.addAttribute("formmode", "add");
			}

		} catch (Exception e) {
			logger.error("Error in  BLBF controller: {}", e.getMessage(), e);
			md.addAttribute("errorMessage", "Error loading BLBF page. Please contact administrator.");
		}

		logger.info("<== Exiting BLBF controller");
		return "BLBF";
	}

	@Autowired
	BLBF_Services BLBF_Servicess;

	/*
	 * @PostMapping("addBLBF")
	 * 
	 * @ResponseBody public String addBLBF(@ModelAttribute MultipartFile file, Model
	 * md, HttpServletRequest rq) { logger.info("==> Entered BLBF method");
	 * 
	 * String userid = (String) rq.getSession().getAttribute("USERID"); String
	 * username = (String) rq.getSession().getAttribute("USERNAME");
	 * 
	 * try { String msg = BLBF_Servicess.addBLBF(file, userid, username);
	 * logger.info("BLBF result: {}", msg); return msg; } catch (Exception e) {
	 * logger.error("Error occurred while Add BLBF: {}", e.getMessage(), e); return
	 * "Error Occurred. Please contact Administrator."; } }
	 */
	@PostMapping("/startBLBFUpload")
	@ResponseBody
	public String startBLBFUpload(@RequestParam("file") MultipartFile file, HttpServletRequest rq) {
		String userid = (String) rq.getSession().getAttribute("USERID");
		String username = (String) rq.getSession().getAttribute("USERNAME");
		String jobId = UUID.randomUUID().toString();

		try {
			BLBF_Servicess.initializeJobStatus(jobId, file, userid, username);
			return jobId;
		} catch (Exception e) {
			return "ERROR_STARTING_JOB";
		}
	}

	@GetMapping("/checkBLBFUpload")
	@ResponseBody
	public ResponseEntity<String> checkBLBFUpload(@RequestParam String jobId) {
		String status = BLBF_Servicess.getJobStatus(jobId);
		if (status.startsWith("COMPLETED:") || status.startsWith("ERROR:"))
			return ResponseEntity.ok(status);
		if (status.equals("PROCESSING"))
			return ResponseEntity.ok("PROCESSING");
		return ResponseEntity.ok("NOT_FOUND");
	}

	private ResponseEntity<byte[]> createExcelTemplate(String sheetName, String fileName, List<String> headers)
			throws Exception {
		XSSFWorkbook workbook = new XSSFWorkbook();
		XSSFSheet sheet = workbook.createSheet(sheetName);

		// 🔹 Header style (bold, centered, grey background, LOCKED)
		CellStyle headerStyle = workbook.createCellStyle();
		Font headerFont = workbook.createFont();
		headerFont.setBold(true);
		headerStyle.setFont(headerFont);
		headerStyle.setAlignment(HorizontalAlignment.CENTER);
		headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
		headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
		headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
		headerStyle.setLocked(true); // Lock header cells

		// 🔹 Create header row
		Row headerRow = sheet.createRow(0);
		for (int i = 0; i < headers.size(); i++) {
			Cell cell = headerRow.createCell(i);
			cell.setCellValue(headers.get(i));
			cell.setCellStyle(headerStyle);
			sheet.autoSizeColumn(i);
		}

		// 🔹 Freeze header row
		sheet.createFreezePane(0, 1);

		// 🔹 Protect sheet with password - this makes ALL cells locked by default
		sheet.protectSheet("123");

		// 🔹 UNLOCK all rows EXCEPT the header by setting the default cell style
		CellStyle unlockedStyle = workbook.createCellStyle();
		unlockedStyle.setLocked(false);

		// Apply unlocked style to ALL columns (Excel will use this for new rows too)
		for (int i = 0; i < headers.size(); i++) {
			sheet.setDefaultColumnStyle(i, unlockedStyle);
		}

		// 🔹 Write workbook to byte array
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		workbook.write(out);
		workbook.close();

		HttpHeaders headersResponse = new HttpHeaders();
		headersResponse.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + fileName);
		headersResponse.setContentType(MediaType.APPLICATION_OCTET_STREAM);

		return ResponseEntity.ok().headers(headersResponse).body(out.toByteArray());
	}

	@GetMapping("/download-templateBDGF")
	public ResponseEntity<byte[]> downloadTemplateBDGF() throws Exception {
		List<String> headers = Arrays.asList("SOL ID", "S No", "A/C No", "Customer ID", "Customer Name", "Open Date",
				"Amount Deposited", "Currency", "Period", "Rate of Interest", "100", "BAL EQUI TO BWP",
				"Outstanding Balance", "Oustndng Bal UGX", "Maturity Date", "Maturity Amount", "Scheme",
				"Cr Pref Int Rate", "SEGMENT", "REFERENCE DATE", "DIFFERENCE", "LIQGAP BUCKET", "MDEP2A BUCKET",
				"MDEP BUCKET", "PERIOD", "EFFECTIVE INTEREST RATE", "SLS BUCKET", "REPORT DATE");
		return createExcelTemplate("DEPOSIT GENERAL", "DEPOSIT GENERAL.xlsx", headers);
	}

	@GetMapping("/download-templateBFDB")
	public ResponseEntity<byte[]> downloadTemplateBFDB() throws Exception {
		List<String> headers = Arrays.asList("SOL ID", "CUST ID", "GENDER", "ACCOUNT NO", "ACCT NAME", "SCHM_CODE",
				"SCHM DESC", "ACCT OPN DATE", "ACCT CLS DATE", "BALANCE AS ON", "CCY", "BAL EQUI TO BWP", "INT RATE",
				"100", "STATUS", "MATURITY DATE", "GL SUB HEAD CODE", "GL SUB HEAD DESC", "TYPE OF ACCOUNTS", "SEGMENT",
				"PERIOD", "EFFECTIVE INTEREST RATE", "SMME", "PIP", "RISK CAT", "CONSTITUTION", "REPORT DATE");
		return createExcelTemplate("DEPOSIT BOOK", "DEPOSIT BOOK.xlsx", headers);
	}

	@GetMapping("/download-templateBLBF")
	public ResponseEntity<byte[]> downloadTemplateBLBF() throws Exception {
		List<String> headers = Arrays.asList("SOL ID", "CUST ID", "ACCOUNT NO", "ACCT NAME", "SCHM_CODE", "SCHM DESC",
				"ACCT OPN DATE", "APPROVED LIMIT", "SANCTION LIMIT", "DISBURSED AMT", "BALANCE AS ON", "CCY",
				"BAL EQUI TO BWP", "INT RATE", "100", "ACCRUED INT AMT", "MONTHLY INTEREST", "LAST INTEREST DEBIT DATE",
				"ACCT CLS FLG", "CLOSE DATE", "GENDER", "CLASSFICATION CODE", "CONSTITUTION CODE", "MATURITY DATE",
				"GL SUB HEAD CODE", "GL SUB HEAD DESC", "TENOR(MONTH)", "EMI", "SEGMENT", "FACILITY", "PAST DUE",
				"PAST DUE DAYS", "ASSET", "PROVISION", "UNSECURED", "INT BUCKET", "STAFF", "SMME", "LABOD", "NEW A/C",
				"UNDRAWN", "SECTOR", "Period", "Effective Interest Rate", "STAGE", "ECL PROVISION", "MAT BUCKET",
				"REPORT DATE");
		return createExcelTemplate("LOAN BOOK", "LOAN BOOK.xlsx", headers);
	}

	@RequestMapping(value = "getMappingData", method = { RequestMethod.GET, RequestMethod.POST })
	public ResponseEntity<?> getMappingData(@RequestParam String selectedColumn) {
		System.out.println("📩 AJAX received column: " + selectedColumn);

		try {
			List<Object[]> data = commonMappingService.getMappingData(selectedColumn);

			if (data.isEmpty()) {
				return ResponseEntity.ok(Collections
						.singletonList(new Object[] { "No instance found for selected column", "", "", "", "", "" }));
			}

			return ResponseEntity.ok(data);
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Collections.emptyList());
		}
	}

	@RequestMapping(value = "CommonMapping", method = { RequestMethod.GET, RequestMethod.POST })
	public String CommonMapping(@RequestParam(required = false) String formmode,
			@RequestParam(required = false) String userid, @RequestParam(required = false) String selectedColumn,
			@RequestParam(required = false) String ACCOUNT_NO, @RequestParam(required = false) Optional<Integer> page,
			@RequestParam(value = "size", required = false) Optional<Integer> size, Model md, HttpServletRequest req) {

		System.out.println("✅ Came to CommonMapping Controller");

		String roleId = (String) req.getSession().getAttribute("ROLEID");

		if (formmode == null || formmode.equals("list")) {
			md.addAttribute("menu", "COMMON MAPPING");
			md.addAttribute("menuname", "COMMON MAPPING");
			md.addAttribute("formmode", "list");
			md.addAttribute("CommonList", commonMappingRepo.getAllData());
		} else if (formmode.equals("add")) {
			md.addAttribute("formmode", formmode);

		} else if (formmode.equals("edit") || formmode.equals("delete")) {
			System.out.println(
					formmode.substring(0, 1).toUpperCase() + formmode.substring(1) + " Account no is " + ACCOUNT_NO);
			md.addAttribute("formmode", formmode);

			BrrsCommonMappingEntity entity = commonMappingRepo.getdatabyAcctNo(ACCOUNT_NO);

			if (entity != null) {
				md.addAttribute("IPSAccessRole", entity);
			} else {
				md.addAttribute("IPSAccessRole", new BrrsCommonMappingEntity());
			}
		}

		return "CommonMapping";
	}

	@RequestMapping(value = "/updateCommonMapping", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public String updateMPLL(@ModelAttribute BrrsCommonMappingEntity CMData) {

		boolean updated = commonMappingService.updateCM(CMData);

		if (updated) {
			return "Updated successfully!";
		} else {
			return "Record not found for update!";
		}
	}

	@RequestMapping(value = "/deleteCommonMapping", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public String deleteCommonMapping(@ModelAttribute BrrsCommonMappingEntity CMData) {
		try {
			boolean deleted = commonMappingService.deleteCM(CMData);

			if (deleted) {
				return "Deleted successfully!";
			} else {
				return "Record not found for deletion!";
			}
		} catch (Exception e) {
			e.printStackTrace();
			return "Error while deleting record: " + e.getMessage();
		}
	}

	// @RequestMapping(value = "Monthly1-Resubmission", method = {
	// RequestMethod.GET, RequestMethod.POST })
	// public String brrsResubmission(Model md, HttpServletRequest req) {
	// System.out.println("Testting");
	// md.addAttribute("menu", "BRRS - BRRS RESUBMISSION");
	// System.out.println("count" + rrReportlist.getReportListmonthly1().size());
	// md.addAttribute("reportlist", rrReportlist.getReportListmonthly1());
	// return "BRRS/BRRSResubmission";
	// }

	// @RequestMapping(value = "Resubmission", method = { RequestMethod.GET,
	// RequestMethod.POST })
	// public String Resubmission(
	// Model md,
	// @RequestParam(value = "rptcode", required = false) String rptcode,
	// @RequestParam(value = "date", required = false) String date,
	// @RequestParam(value = "version", required = false) String version,
	// HttpServletRequest req) {
	// System.out.println("rptcode: " + rptcode);
	// System.out.println("date: " + date);
	// System.out.println("version: " + version);
	// RRReport data = rrReportlist.getReportbyrptcode(rptcode);
	// md.addAttribute("reportlist1", data);
	// md.addAttribute("menu", data.getRptDescription());
	// md.addAttribute("domain", data.getDomainId());
	// md.addAttribute("rptcode", data.getRptCode());
	// List<Object[]> resubmissionData = regulatoryreportservices.getResub(rptcode);
	// md.addAttribute("Resubmitdata", resubmissionData);
	// md.addAttribute("reportlist", rrReportlist.getReportListmonthly1());
	// return "BRRS/BRRSResubmissionform";
	// }
	@RequestMapping(value = "Monthly1-Resubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String brrsResubmission(Model md, HttpServletRequest req) {
		// String roleId = (String) req.getSession().getAttribute("ROLEID");
		// String domainid = (String) req.getSession().getAttribute("DOMAINID");
		md.addAttribute("menu", "BRRS - BRRS RESUBMISSION");
		System.out.println("count" + rrReportlist.getReportListbrrs().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrs());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "QuarterlyResub", method = { RequestMethod.GET, RequestMethod.POST })
	public String brrsQuarterlyResub(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "BRRS - BRRS QUARTERLY RESUBMISSION");

		System.out.println("Quarterly count: " + rrReportlist.getReportListbrrsQ().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsQ());

		return "BRRS/BRRSResubmission";
	}

	@RequestMapping(value = "HalfYearlyResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String HalfYearlyResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "BRRS - BRRS Half Yearly RESUBMISSION");

		System.out.println("count: " + rrReportlist.getReportListbrrsH().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsH());

		return "BRRS/BRRSResubmission";
	}

	@RequestMapping(value = "Top100borrowerResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String Top100borrowerResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- Top100 borrower Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsTB().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsTB());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "IRRBBResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String IRRBBResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- IRRBB Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsIRRBB().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsIRRBB());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "UFCEResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String UFCEResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- UFCE Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsUFCE().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsUFCE());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "BGREPORTResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String BGREPORTResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- BG REPORT Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsBG().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsBG());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "DISBBiannualReturnResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String DISBBiannualReturnResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- DISB Biannual Return Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsDBR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsDBR());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "DISBAnnualReturnResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String DISBAnnualReturnResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- DISB Annual Return Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsDAR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsDAR());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "AMLCFTResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String AMLCFTResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- AMLCFT Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsAML().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsAML());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "FSIResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String FSIResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- FSI Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsFSI().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsFSI());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "CPRResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String CPRResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- CPR Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsCPR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsCPR());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "NSFRResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String NSFRResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- NSFR Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsNSFR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsNSFR());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "LCRResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String LCRResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- LCR Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsLCR().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsLCR());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "DISBMonthlyAndQuaterlyResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String DISBMonthlyAndQuaterlyResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- DISB Monthly And Quaterly Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsDMQ().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsDMQ());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "PulaCFSResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String PulaCFSResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- Pula CFS Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsPCFS().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsPCFS());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "Pillar3DisclosureResubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String Pillar3DisclosureResubmission(Model md, HttpServletRequest req) {
		md.addAttribute("menu", "RBR Reports- Pillar 3 Disclosure Resubmission");
		System.out.println("count" + rrReportlist.getReportListbrrsP3().size());
		md.addAttribute("reportlist", rrReportlist.getReportListbrrsP3());

		return "BRRS/BRRSResubmission";

	}

	@RequestMapping(value = "Resubmission", method = { RequestMethod.GET, RequestMethod.POST })
	public String Resubmission(Model md, @RequestParam(value = "rptcode", required = false) String rptcode,
			HttpServletRequest req) {
		// String roleId = (String) req.getSession().getAttribute("ROLEID");
		// String domainid = (String) req.getSession().getAttribute("DOMAINID");
		RRReport data = rrReportlist.getReportbyrptcode(rptcode);
		md.addAttribute("reportlist", data);
		md.addAttribute("menu", data.getRptDescription());
		md.addAttribute("domain", data.getDomainId());
		md.addAttribute("rptcode", data.getRptCode());
		md.addAttribute("reportResubDate", data.getReportResubDate());
		List<Object[]> resubmissionData = regulatoryreportservices.getResub(rptcode);
		md.addAttribute("Resubmitdata", resubmissionData);
		md.addAttribute("reportlist", rrReportlist.getReportListbrrs());

		return "BRRS/BRRSResubmissionform";

	}

	@GetMapping("/toDownloadExcel")
	public String redirectToDownloadExcel(@RequestParam String asondate, @RequestParam String fromdate,
			@RequestParam String todate, @RequestParam String currency, @RequestParam String type,
			@RequestParam String version, @RequestParam String filename) {

		String redirectUrl = String.format(
				"redirect:/Reports/downloadConsolidatedExcel?asondate=%s&fromdate=%s&todate=%s&currency=%s&type=%s&version=%s&filename=%s",
				asondate, fromdate, todate, currency, type, version, filename);

		return redirectUrl;
	}

	@RequestMapping(value = "CONSOLIDATED_REPORT", method = { RequestMethod.GET, RequestMethod.POST })
	public String CONSOLIDATED_REPORT(@RequestParam(required = false) String formmode,
			@RequestParam(required = false) String tranid, @RequestParam(required = false) Optional<Integer> page,
			@RequestParam(value = "size", required = false) Optional<Integer> size, Model md, HttpServletRequest req,
			@RequestParam(value = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		md.addAttribute("activeMenu", "Reports");
		md.addAttribute("activePage", "CentralBank");
		String USERID = (String) req.getSession().getAttribute("USERID");
		md.addAttribute("USERID", USERID);
		logger.info("==> Entered CosolidatedReport controller || Formmode: {}", formmode);

		if (formmode == null || formmode.equals("list")) {
			md.addAttribute("formmode", "list");

			String reportDate = GeneralMasterRepos.findLastUploadedReportDate(); // DD-MM-YYYY

			DateTimeFormatter input = DateTimeFormatter.ofPattern("dd-MM-yyyy");
			DateTimeFormatter output = DateTimeFormatter.ofPattern("yyyy-MM-dd");

			String htmlDate = LocalDate.parse(reportDate, input).format(output);

			md.addAttribute("LastUploadedDate", htmlDate);

		}
		if (date != null) {
			md.addAttribute("LastUploadedDate", date.toString());
		}
		return "CosolidatedReport";
	}

	@RequestMapping(value = "trigger", method = { RequestMethod.GET, RequestMethod.POST })
	public String trigger(@RequestParam(required = false) String formmode, Model md, HttpServletRequest req) {

		String USERID = (String) req.getSession().getAttribute("USERID");
		md.addAttribute("USERID", USERID);
		logger.info("==> Entered MCBL controller || Formmode: {}", formmode);

		logger.info("<== Exiting trigger controller");
		return "Trigger";
	}

	@GetMapping("/toDownloadRBRExcel")
	public String redirectToDownloadRBRExcel(@RequestParam String asondate, @RequestParam String fromdate,
			@RequestParam String todate, @RequestParam String currency, @RequestParam String type,
			@RequestParam String version, @RequestParam String filename) {

		String redirectUrl = String.format(
				"redirect:/Reports/downloadRBRConsolidatedExcel?asondate=%s&fromdate=%s&todate=%s&currency=%s&type=%s&version=%s&filename=%s",
				asondate, fromdate, todate, currency, type, version, filename);

		return redirectUrl;
	}

	@RequestMapping(value = "ADISB_CONSOLIDATED_REPORT", method = { RequestMethod.GET, RequestMethod.POST })
	public String ADISB_CONSOLIDATED_REPORT(@RequestParam(required = false) String formmode, Model md,
			HttpServletRequest req) {

		md.addAttribute("activeMenu", "Reports");
		md.addAttribute("activePage", "CentralBank");

		String USERID = (String) req.getSession().getAttribute("USERID");
		md.addAttribute("USERID", USERID);
		logger.info("==> Entered ADISBCosolidatedReport controller || Formmode: {}", formmode);

		System.out.println("Enter into navigation controller");
		if (formmode == null || formmode.equals("list")) {
			md.addAttribute("formmode", "list");

			String reportDate = GeneralMasterRepos.findLastUploadedReportDate(); // DD-MM-YYYY

			DateTimeFormatter input = DateTimeFormatter.ofPattern("dd-MM-yyyy");
			DateTimeFormatter output = DateTimeFormatter.ofPattern("yyyy-MM-dd");

			String htmlDate = LocalDate.parse(reportDate, input).format(output);

			md.addAttribute("LastUploadedDate", htmlDate);

		}

		return "ADISBConsolidatedReport"; // HTML name
	}

	@RequestMapping(value = "MDISB_CONSOLIDATED_REPORT", method = { RequestMethod.GET, RequestMethod.POST })
	public String MDISB_CONSOLIDATED_REPORT(@RequestParam(required = false) String formmode, Model md,
			HttpServletRequest req) {

		md.addAttribute("activeMenu", "Reports");
		md.addAttribute("activePage", "CentralBank");

		String USERID = (String) req.getSession().getAttribute("USERID");
		md.addAttribute("USERID", USERID);
		logger.info("==> Entered MDISBCosolidatedReport controller || Formmode: {}", formmode);

		System.out.println("Enter into navigation controller");
		if (formmode == null || formmode.equals("list")) {
			md.addAttribute("formmode", "list");

			String reportDate = GeneralMasterRepos.findLastUploadedReportDate(); // DD-MM-YYYY

			DateTimeFormatter input = DateTimeFormatter.ofPattern("dd-MM-yyyy");
			DateTimeFormatter output = DateTimeFormatter.ofPattern("yyyy-MM-dd");

			String htmlDate = LocalDate.parse(reportDate, input).format(output);

			md.addAttribute("LastUploadedDate", htmlDate);

		}

		return "MDISBConsolidatedReport"; // HTML name
	}

	@RequestMapping(value = "BDISB_CONSOLIDATED_REPORT", method = { RequestMethod.GET, RequestMethod.POST })
	public String BDISB_CONSOLIDATED_REPORT(@RequestParam(required = false) String formmode, Model md,
			HttpServletRequest req) {

		md.addAttribute("activeMenu", "Reports");
		md.addAttribute("activePage", "CentralBank");

		String USERID = (String) req.getSession().getAttribute("USERID");
		md.addAttribute("USERID", USERID);
		logger.info("==> Entered BDISBCosolidatedReport controller || Formmode: {}", formmode);

		System.out.println("Enter into navigation controller");
		if (formmode == null || formmode.equals("list")) {
			md.addAttribute("formmode", "list");
		}

		return "BDISBConsolidatedReport"; // HTML name
	}

	@RequestMapping(value = "PULA_CFS_CONSOLIDATED_REPORT", method = { RequestMethod.GET, RequestMethod.POST })
	public String PULA_CFS_CONSOLIDATED_REPORT(@RequestParam(required = false) String formmode, Model md,
			HttpServletRequest req) {

		md.addAttribute("activeMenu", "Reports");
		md.addAttribute("activePage", "CentralBank");

		String USERID = (String) req.getSession().getAttribute("USERID");
		md.addAttribute("USERID", USERID);
		logger.info("==> Entered PULA CFS Cosolidated Report controller || Formmode: {}", formmode);

		System.out.println("Enter into navigation controller");
		if (formmode == null || formmode.equals("list")) {
			md.addAttribute("formmode", "list");

			String reportDate = GeneralMasterRepos.findLastUploadedReportDate(); // DD-MM-YYYY

			DateTimeFormatter input = DateTimeFormatter.ofPattern("dd-MM-yyyy");
			DateTimeFormatter output = DateTimeFormatter.ofPattern("yyyy-MM-dd");

			String htmlDate = LocalDate.parse(reportDate, input).format(output);

			md.addAttribute("LastUploadedDate", htmlDate);

		}

		return "PULA_CFSConsolidatedReport"; // HTML name
	}
	
	@RequestMapping(value = "PILLER_3_DISCLOSURE_CONSOLIDATED_REPORT", method = { RequestMethod.GET, RequestMethod.POST })
	public String PILLER_3_DISCLOSURE_CONSOLIDATED_REPORT(@RequestParam(required = false) String formmode, Model md,
			HttpServletRequest req) {

		md.addAttribute("activeMenu", "Reports");
		md.addAttribute("activePage", "CentralBank");

		String USERID = (String) req.getSession().getAttribute("USERID");
		md.addAttribute("USERID", USERID);
		logger.info("==> Entered Piller 3 Disclosure Cosolidated Report controller || Formmode: {}", formmode);

		System.out.println("Enter into navigation controller");
		if (formmode == null || formmode.equals("list")) {
			md.addAttribute("formmode", "list");

			String reportDate = GeneralMasterRepos.findLastUploadedReportDate(); // DD-MM-YYYY

			DateTimeFormatter input = DateTimeFormatter.ofPattern("dd-MM-yyyy");
			DateTimeFormatter output = DateTimeFormatter.ofPattern("yyyy-MM-dd");

			String htmlDate = LocalDate.parse(reportDate, input).format(output);

			md.addAttribute("LastUploadedDate", htmlDate);

		}

		return "PILLER_3_DISCLOSUREConsolidatedReport"; // HTML name
	}

	

	@RequestMapping(value = "UFCE_CONSOLIDATED_REPORT", method = { RequestMethod.GET, RequestMethod.POST })
	public String UFCE_CONSOLIDATED_REPORT(@RequestParam(required = false) String formmode, Model md,
	        HttpServletRequest req) {

	    md.addAttribute("activeMenu", "Reports");
	    md.addAttribute("activePage", "CentralBank");

	    String USERID = (String) req.getSession().getAttribute("USERID");
	    md.addAttribute("USERID", USERID);

	    logger.info("==> Entered UFCECosolidatedReport controller || Formmode: {}", formmode);

	    System.out.println("Enter into navigation controller");

	    if (formmode == null || formmode.equals("list")) {
	        md.addAttribute("formmode", "list");

	        String reportDate = GeneralMasterRepos.findLastUploadedReportDate(); // DD-MM-YYYY

	        DateTimeFormatter input = DateTimeFormatter.ofPattern("dd-MM-yyyy");
	        DateTimeFormatter output = DateTimeFormatter.ofPattern("yyyy-MM-dd");

	        String htmlDate = LocalDate.parse(reportDate, input).format(output);

	        md.addAttribute("LastUploadedDate", htmlDate);
	    }

	    return "UFCEConsolidatedReport"; // HTML name
	}
	
	@RequestMapping(value = "BG_CONSOLIDATED_REPORT", method = { RequestMethod.GET, RequestMethod.POST })
	public String BG_CONSOLIDATED_REPORT(@RequestParam(required = false) String formmode, Model md,
	        HttpServletRequest req) {

	    md.addAttribute("activeMenu", "Reports");
	    md.addAttribute("activePage", "CentralBank");

	    String USERID = (String) req.getSession().getAttribute("USERID");
	    md.addAttribute("USERID", USERID);

	    logger.info("==> Entered BG CosolidatedReport controller || Formmode: {}", formmode);

	    System.out.println("Enter into navigation controller");

	    if (formmode == null || formmode.equals("list")) {
	        md.addAttribute("formmode", "list");

	        String reportDate = GeneralMasterRepos.findLastUploadedReportDate(); // DD-MM-YYYY

	        DateTimeFormatter input = DateTimeFormatter.ofPattern("dd-MM-yyyy");
	        DateTimeFormatter output = DateTimeFormatter.ofPattern("yyyy-MM-dd");

	        String htmlDate = LocalDate.parse(reportDate, input).format(output);

	        md.addAttribute("LastUploadedDate", htmlDate);
	    }

	    return "BGConsolidatedReport"; // HTML name
	}

	
	@GetMapping("dashboardChartData")
	@ResponseBody
	public Map<String, Object> getDashboardChartData(@RequestParam("lastUploadedDate") String lastUploadedDate)
			throws Exception {

		System.out.println("Last Uploaded Date : " + lastUploadedDate);

		SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy");
		Date reportDate = sdf.parse(lastUploadedDate);

		Map<String, Object> map = new HashMap();

		map.put("totalCount", GeneralMasterRepos.getTotalCount(reportDate));
		map.put("mcblCount", GeneralMasterRepos.getMcblCount(reportDate));
		map.put("depositBookCount", GeneralMasterRepos.getDepositBookCount(reportDate));
		map.put("depositGeneralCount", GeneralMasterRepos.getDepositGeneralCount(reportDate));
		map.put("loanBookCount", GeneralMasterRepos.getLoanBookCount(reportDate));

		return map;
	}
	
	
	
	@RequestMapping(value = "/Reports/CRB/downloadSummary", method = RequestMethod.GET)
	@ResponseBody
	public ResponseEntity<byte[]> downloadCRBSummary(
	        @RequestParam String todate,
	        @RequestParam(required = false) String type,
	        @RequestParam(required = false) BigDecimal version) throws Exception {

	    byte[] excel;
	    String fileName;

	    if ("ARCHIVAL".equals(type)) {
	        excel = brrs_crb_reportservice.getExcelCRBARCHIVAL("CRB", "CRB", null, todate, null, null, type, version);
	        fileName = "CRB_Archive_Summary.xlsx";
	    } else {
	        excel = brrs_crb_reportservice.getCRBExcel("CRB", "CRB", null, todate, null, null, type, version);
	        fileName = "CRB_Summary.xlsx";
	    }

	    HttpHeaders headers = new HttpHeaders();
	    headers.setContentType(MediaType.parseMediaType(
	            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
	    headers.setContentDispositionFormData("attachment", fileName);
	    headers.setContentLength(excel.length);

	    return new ResponseEntity<>(excel, headers, HttpStatus.OK);
	}
	
	@PostMapping("/Reports/CRB/upload")          // see the note on the path below
	@ResponseBody
	public ResponseEntity<String> uploadCRB(@RequestParam("file") MultipartFile file,
	        @RequestParam("todate") String todate) {
	    try {
	        int count = brrs_crb_reportservice.uploadCRBFile(file, todate);
	        return ResponseEntity.ok(count + " records uploaded successfully.");
	    } catch (IllegalArgumentException e) {
	        return ResponseEntity.badRequest().body(e.getMessage());
	    } catch (Exception e) {
	        e.printStackTrace();
	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Upload failed: " + e.getMessage());
	    }
	}
}
	
	    
	

	

