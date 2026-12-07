import { Component, EventEmitter, Input, Output } from '@angular/core';

@Component({
  selector: 'app-image-upload',
  templateUrl: './image-upload.component.html',
  styleUrls: ['./image-upload.component.css'],
  standalone: false,
})
export class ImageUploadComponent {
  @Input() currentImageUrl?: string;
  @Input() placeholder: string = 'Upload Image';
  @Input() maxSizeMB: number = 5;
  @Input() uploadProgress: number = 0;
  @Output() fileSelected = new EventEmitter<File>();

  selectedFile?: File;
  previewUrl?: string;
  isDragging = false;
  error?: string;

  ngOnInit() {
    if (this.currentImageUrl) {
      this.previewUrl = this.currentImageUrl;
    }
  }

  onFileSelected(event: Event) {
    const input = event.target as HTMLInputElement;
    if (input.files && input.files[0]) {
      this.handleFile(input.files[0]);
    }
  }

  onDragOver(event: DragEvent) {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging = true;
  }

  onDragLeave(event: DragEvent) {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging = false;
  }

  onDrop(event: DragEvent) {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging = false;

    if (event.dataTransfer?.files && event.dataTransfer.files[0]) {
      this.handleFile(event.dataTransfer.files[0]);
    }
  }

  private handleFile(file: File) {
    this.error = undefined;

    // Validate file type
    if (!file.type.startsWith('image/')) {
      this.error = 'Please select an image file';
      return;
    }

    // Validate file size
    const maxSizeBytes = this.maxSizeMB * 1024 * 1024;
    if (file.size > maxSizeBytes) {
      this.error = `File size must be less than ${this.maxSizeMB}MB`;
      return;
    }

    this.selectedFile = file;

    // Create preview
    const reader = new FileReader();
    reader.onload = (e) => {
      this.previewUrl = e.target?.result as string;
    };
    reader.readAsDataURL(file);

    // Emit the file
    this.fileSelected.emit(file);
  }

  clearImage() {
    this.selectedFile = undefined;
    this.previewUrl = this.currentImageUrl;
    this.error = undefined;
  }
}
