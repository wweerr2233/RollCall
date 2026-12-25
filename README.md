# RollCall 随机点名

基于java的随机点名程序：自动生成 `name.txt` 名单，点击「点名」随机抽取姓名并调用系统语音播报

## 目录结构

```
RollCall/
├─ src/RollCall.java       源代码
├─ RollCall.jar            可执行 jar
├─ name.txt                名单文件
├─ build.bat               重新编译并打包
├─ Run_RollCall.bat         用 javaw 启动 jar
└─ build/                  编译输出的 class 文件
```

## 使用方法

1. 双击 `RollCall.jar`（或 `Run_RollCall.bat`，或命令行 `java -jar RollCall.jar`）启动。
2. 首次运行会在 jar 同目录自动生成 `name.txt`，里面带有 12 个示例姓名。
3. 点击「编辑名单」用记事本修改 `name.txt`，每行一个姓名，保存即可；以 `#` 开头的行会被忽略。
4. 点击「点名」（或按空格键），程序随机抽取一个姓名显示出来，并自动用系统语音念出姓名。
5. 勾选「本轮不重复抽取」时，同一轮内不会重复点到同一个人，一轮点完后自动开始新一轮；
   勾选「语音播报」控制是否朗读。每次点名都会重新读取 `name.txt`，改完名单无需重启程序。

## 语音播报说明

- Windows：通过系统自带的 PowerShell + `System.Speech` 语音合成播报（常驻一个隐藏子进程，优先选择中文女声）。
- macOS：调用 `say`；Linux：调用 `espeak-ng` / `espeak`。

## 重新编译

需要 JDK 17 及以上，在项目目录双击 `build.bat`，或执行：

```
javac -encoding UTF-8 --release 17 -d build src\RollCall.java
jar --create --file RollCall.jar --main-class RollCall -C build .
```