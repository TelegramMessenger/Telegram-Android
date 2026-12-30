from collections import defaultdict
import sys
from zipfile import ZipFile

def compareFiles(first, second):
	while True:
		firstBytes = first.read(4096)
		secondBytes = second.read(4096)
		if firstBytes != secondBytes:
			return False

		if firstBytes == b"" and secondBytes == b"":
			break

	return True

def compare(first, second):
	FILES_TO_IGNORE = ["META-INF/MANIFEST.MF", "META-INF/CERT.RSA", "META-INF/CERT.SF"]

	with ZipFile(first, 'r') as firstZip, ZipFile(second, 'r') as secondZip:
		firstList = [info for info in firstZip.infolist() if info.filename not in FILES_TO_IGNORE]
		secondList = [info for info in secondZip.infolist() if info.filename not in FILES_TO_IGNORE]

		if len(firstList) != len(secondList):
			print("APKs has different amount of files (%d != %d)" % (len(firstList), len(secondList)))
			return False

		secondByName = defaultdict(list)
		for secondInfo in secondList:
			secondByName[secondInfo.filename].append(secondInfo)

		for firstInfo in firstList:
			candidates = secondByName.get(firstInfo.filename)
			if not candidates:
				print("file %s not found in second APK" % firstInfo.filename)
				return False

			secondInfo = candidates.pop(0)
			if not candidates:
				del secondByName[firstInfo.filename]

			with firstZip.open(firstInfo, 'r') as firstFile, secondZip.open(secondInfo, 'r') as secondFile:
				if compareFiles(firstFile, secondFile) != True:
					print("APK file %s does not match" % firstInfo.filename)
					return False

		if secondByName:
			for remaining in secondByName.values():
				for secondInfo in remaining:
					print("file %s not found in first APK" % secondInfo.filename)
			return False

	return True

if __name__ == '__main__':
	if len(sys.argv) != 3:
		print("Usage: apkdiff <pathToFirstApk> <pathToSecondApk>")
		sys.exit(1)

	if sys.argv[1] == sys.argv[2] or compare(sys.argv[1], sys.argv[2]) == True:
		print("APKs are the same!")
	else:
		print("APKs are different!")
		sys.exit(1)
