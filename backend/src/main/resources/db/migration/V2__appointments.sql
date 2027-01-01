-- 知华科技 · https://www.zhuatech.cn/
CREATE TABLE bd_store (code CHAR(1) PRIMARY KEY, title VARCHAR(32) NOT NULL, revision INT NOT NULL DEFAULT 1);
CREATE TABLE bd_service (id INT AUTO_INCREMENT PRIMARY KEY, store CHAR(1) NOT NULL, title VARCHAR(32) NOT NULL, minutes INT NOT NULL, active INT NOT NULL, UNIQUE(store,title), FOREIGN KEY(store) REFERENCES bd_store(code));
CREATE TABLE bd_staff (id INT AUTO_INCREMENT PRIMARY KEY, store CHAR(1) NOT NULL, title VARCHAR(32) NOT NULL, capacity INT NOT NULL, active INT NOT NULL, UNIQUE(store,title), FOREIGN KEY(store) REFERENCES bd_store(code));
CREATE TABLE bd_shift (staff INT NOT NULL, workday DATE NOT NULL, start_min INT NOT NULL, end_min INT NOT NULL, pause_min INT NOT NULL, resume_min INT NOT NULL, capacity INT NOT NULL, PRIMARY KEY(staff,workday), FOREIGN KEY(staff) REFERENCES bd_staff(id));
CREATE TABLE bd_booking (
 id CHAR(36) PRIMARY KEY, owner_key CHAR(36) NOT NULL, store CHAR(1) NOT NULL, staff INT NOT NULL, service INT NOT NULL, service_name VARCHAR(32) NOT NULL, staff_name VARCHAR(32) NOT NULL,
 workday DATE NOT NULL, start_min INT NOT NULL, end_min INT NOT NULL, phase VARCHAR(12) NOT NULL, version INT NOT NULL,
 customer VARCHAR(32) NOT NULL, phone VARCHAR(11) NOT NULL, pin CHAR(6) NOT NULL, created_ms BIGINT NOT NULL,
 FOREIGN KEY(staff) REFERENCES bd_staff(id), FOREIGN KEY(service) REFERENCES bd_service(id),
 INDEX(store,workday,start_min), INDEX(staff,workday,phase), INDEX(owner_key,created_ms)
);
INSERT INTO bd_store(code,title) VALUES ('A','滨江工作室'),('B','静安工作室');
INSERT INTO bd_service(store,title,minutes,active) VALUES ('A','证件照拍摄',30,1),('A','个人写真',90,1),('A','形象照精修',45,1),('B','家庭合影',60,1),('B','商务肖像',45,1);
INSERT INTO bd_staff(store,title,capacity,active) VALUES ('A','周遥',1,1),('A','陆川',2,1),('B','陈乔',1,1),('B','江舟',1,1);
